package com.seniorlabs.resumos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.seniorlabs.resumos.ia.ContentGeneratorClient;
import com.seniorlabs.resumos.ia.ContentGeneratorClient.RespostaIa;
import com.seniorlabs.resumos.shared.error.IaTimeoutException;
import com.seniorlabs.resumos.support.PostgresTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Testes de integração ponta a ponta da API (HTTP → serviços → PostgreSQL real).
 * O único ponto simulado é o Content Generator, que é externo.
 */
@SpringBootTest(properties = "app.ia.rate-limit.requisicoes-por-minuto=1000")
@AutoConfigureMockMvc
@EnabledIf("com.seniorlabs.resumos.support.PostgresTestSupport#bancoDisponivel")
class ResumosApiIntegrationTest extends PostgresTestSupport {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoBean
    private ContentGeneratorClient contentGenerator;

    @BeforeEach
    void limparBanco() {
        jdbc.execute("TRUNCATE disciplina RESTART IDENTITY CASCADE");
    }

    // ---------- CRUD ----------

    @Test
    void crudCompletoDeDisciplinaAulaEResumo() throws Exception {
        long disciplinaId = criarDisciplina("Matemática");
        long aulaId = criarAula(disciplinaId, "Aula 03 - Funções", 3);

        mvc.perform(get("/api/disciplinas/{id}/aulas", disciplinaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].possuiResumo").value(false));

        // cria (201) e depois substitui (200) o resumo — uma aula tem um resumo
        salvarResumo(aulaId, "Funções", "Domínio e imagem.", "[\" Funções \", \"#álgebra\"]", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tags", contains("álgebra", "funções")))
                .andExpect(jsonPath("$.origem").value("MANUAL"))
                .andExpect(jsonPath("$.disciplinaNome").value("Matemática"));
        salvarResumo(aulaId, "Funções (revisado)", "Domínio, contradomínio e imagem.", "[\"funções\"]", "IA_TEXTO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Funções (revisado)"))
                .andExpect(jsonPath("$.tags", contains("funções")))
                .andExpect(jsonPath("$.origem").value("IA_TEXTO"));

        mvc.perform(get("/api/aulas/{id}", aulaId)).andExpect(jsonPath("$.possuiResumo").value(true));
        mvc.perform(get("/api/aulas/{id}/resumo", aulaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conteudo").value("Domínio, contradomínio e imagem."));

        // excluir a disciplina remove aulas e resumos em cascata
        mvc.perform(delete("/api/disciplinas/{id}", disciplinaId)).andExpect(status().isNoContent());
        mvc.perform(get("/api/aulas/{id}", aulaId)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from resumo", Long.class)).isZero();
    }

    @Test
    void validacoesEErrosRetornamProblemDetail() throws Exception {
        mvc.perform(post("/api/disciplinas").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.erros.nome").value("O nome é obrigatório"));

        criarDisciplina("História");
        mvc.perform(post("/api/disciplinas").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"história\"}"))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/disciplinas/999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail", containsString("999")));
        mvc.perform(get("/api/aulas/999/resumo")).andExpect(status().isNotFound());
        mvc.perform(get("/api/resumos").param("ordenacao", "INVALIDA")).andExpect(status().isBadRequest());
    }

    // ---------- Busca ----------

    @Test
    void buscaFullTextComRelevanciaFiltrosEOrdenacao() throws Exception {
        long matematica = criarDisciplina("Matemática");
        long historia = criarDisciplina("História");
        long aulaFuncoes = criarAula(matematica, "Funções", 1);
        long aulaEquacoes = criarAula(matematica, "Equações", 2);
        long aulaRevolucao = criarAula(historia, "Revolução Francesa", 1);

        salvarResumo(aulaFuncoes, "Função afim", "A função afim tem gráfico em reta. Toda função associa valores.",
                "[\"funções\", \"álgebra\"]", null);
        salvarResumo(aulaEquacoes, "Equações do 1º grau", "Resolver equações. Uma equação pode envolver uma função. "
                + "Texto mais longo para ordenar por tamanho.", "[\"álgebra\"]", null);
        salvarResumo(aulaRevolucao, "Revolução de 1789", "Queda da Bastilha e fim do absolutismo.",
                "[\"frança\"]", null);

        // busca em título + conteúdo, sem acento e com stemming ("funcao" encontra "função"/"funções")
        mvc.perform(get("/api/resumos").param("q", "funcao"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                // "Função afim" tem o termo no título (peso maior) e mais ocorrências: vem primeiro
                .andExpect(jsonPath("$.itens[0].titulo").value("Função afim"))
                .andExpect(jsonPath("$.itens[0].disciplinaNome").value("Matemática"));

        mvc.perform(get("/api/resumos").param("q", "bastilha"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].aulaTitulo").value("Revolução Francesa"));

        // filtros por disciplina, aula e tags (precisa ter TODAS as tags)
        mvc.perform(get("/api/resumos").param("disciplinaId", String.valueOf(historia)))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/api/resumos").param("aulaId", String.valueOf(aulaEquacoes)))
                .andExpect(jsonPath("$.itens[0].titulo").value("Equações do 1º grau"));
        mvc.perform(get("/api/resumos").param("tags", "Álgebra"))
                .andExpect(jsonPath("$.total").value(2));
        mvc.perform(get("/api/resumos").param("tags", "álgebra", "funções"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.itens[0].tags", contains("álgebra", "funções")));

        // ordenação por tamanho (maior primeiro) e paginação
        mvc.perform(get("/api/resumos").param("ordenacao", "TAMANHO").param("tamanho", "2"))
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.itens", hasSize(2)))
                .andExpect(jsonPath("$.itens[0].titulo").value("Equações do 1º grau"));
        mvc.perform(get("/api/resumos").param("ordenacao", "TAMANHO").param("direcao", "ASC"))
                .andExpect(jsonPath("$.itens[0].titulo").value("Revolução de 1789"));

        mvc.perform(get("/api/tags")).andExpect(jsonPath("$", contains("álgebra", "frança", "funções")));
    }

    // ---------- Extração + IA ----------

    @Test
    void fluxoUploadPreviewResumoIaESalvar() throws Exception {
        long aulaId = criarAula(criarDisciplina("Biologia"), "Fotossíntese", 1);
        when(contentGenerator.completar(anyString(), anyInt()))
                .thenReturn(new RespostaIa("Plantas produzem energia a partir da luz.\nTAGS: fotossíntese, botânica", 80, 40));

        // 1) upload + extração no backend (pré-visualização)
        MockMultipartFile arquivo = new MockMultipartFile("arquivo", "aula.txt", "text/plain",
                "A fotossíntese ocorre nos cloroplastos.".getBytes(StandardCharsets.UTF_8));
        String texto = lerJson(mvc.perform(multipart("/api/extracoes").file(arquivo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("TXT"))).get("texto").asText();

        // 2) resumo inteligente do texto extraído
        JsonNode gerado = lerJson(mvc.perform(post("/api/ia/resumos/texto").contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("texto", texto, "aulaId", aulaId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origem").value("IA_TEXTO"))
                .andExpect(jsonPath("$.tagsSugeridas", contains("fotossíntese", "botânica"))));

        // 3) salva como resumo da aula
        salvarResumo(aulaId, "Fotossíntese", gerado.get("conteudo").asText(), "[\"fotossíntese\"]", "IA_TEXTO")
                .andExpect(status().isCreated());
        mvc.perform(get("/api/resumos").param("q", "plantas")).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void geracaoPorTemaEErrosDaIa() throws Exception {
        when(contentGenerator.completar(anyString(), anyInt())).thenReturn(new RespostaIa("Resumo do tema.", 1, 1));
        mvc.perform(post("/api/ia/resumos/tema").contentType(MediaType.APPLICATION_JSON).content("{\"tema\":\"Fotossíntese\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origem").value("IA_TEMA"))
                .andExpect(jsonPath("$.conteudo").value("Resumo do tema."));

        when(contentGenerator.completar(anyString(), anyInt())).thenThrow(new IaTimeoutException("lento", null));
        mvc.perform(post("/api/ia/resumos/tema").contentType(MediaType.APPLICATION_JSON).content("{\"tema\":\"Fotossíntese\"}"))
                .andExpect(status().isGatewayTimeout())
                .andExpect(header().string("Content-Type", containsString("application/problem+json")));

        mvc.perform(post("/api/ia/resumos/tema").contentType(MediaType.APPLICATION_JSON).content("{\"tema\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void uploadDeFormatoNaoSuportadoRetorna422() throws Exception {
        MockMultipartFile png = new MockMultipartFile("arquivo", "foto.png", "image/png",
                getClass().getResourceAsStream("/arquivos/imagem.png").readAllBytes());

        mvc.perform(multipart("/api/extracoes").file(png))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("PDF, DOCX ou TXT")));
    }

    // ---------- helpers ----------

    private long criarDisciplina(String nome) throws Exception {
        return lerJson(mvc.perform(post("/api/disciplinas").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"" + nome + "\"}"))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private long criarAula(long disciplinaId, String titulo, int numero) throws Exception {
        return lerJson(mvc.perform(post("/api/disciplinas/{id}/aulas", disciplinaId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titulo\":\"" + titulo + "\",\"numero\":" + numero + "}"))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private ResultActions salvarResumo(long aulaId, String titulo, String conteudo, String tagsJson, String origem)
            throws Exception {
        String corpo = "{\"titulo\":" + mapper.writeValueAsString(titulo)
                + ",\"conteudo\":" + mapper.writeValueAsString(conteudo)
                + ",\"tags\":" + tagsJson
                + (origem == null ? "" : ",\"origem\":\"" + origem + "\"") + "}";
        return mvc.perform(put("/api/aulas/{id}/resumo", aulaId).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private JsonNode lerJson(ResultActions acoes) throws Exception {
        return mapper.readTree(acoes.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }
}

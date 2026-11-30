package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.aula.Aula;
import com.seniorlabs.resumos.aula.AulaService;
import com.seniorlabs.resumos.disciplina.Disciplina;
import com.seniorlabs.resumos.ia.ContentGeneratorClient.RespostaIa;
import com.seniorlabs.resumos.ia.IaDtos.ResumoGeradoResponse;
import com.seniorlabs.resumos.resumo.OrigemResumo;
import com.seniorlabs.resumos.shared.error.IaTimeoutException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IaServiceTest {

    private static final int MAX_POR_BLOCO = 200;

    private final ContentGeneratorClient client = mock(ContentGeneratorClient.class);
    private final AulaService aulaService = mock(AulaService.class);
    private final ContentGeneratorProperties props = new ContentGeneratorProperties(
            "http://auth", "http://completions", "key", "secret", "tenant", "AZURE_OPEN_AI", "gpt-3.5-turbo",
            0.4, 1500, 300, Duration.ofSeconds(1), Duration.ofSeconds(5), MAX_POR_BLOCO, 5, 3, 1);
    private final IaService service = new IaService(client, props, aulaService);

    @Test
    void textoCurtoFazUmaUnicaChamadaESeparaAsTags() {
        when(client.completar(anyString(), anyInt()))
                .thenReturn(new RespostaIa("Resumo sobre funções.\nTAGS: funções, álgebra", 50, 20));

        ResumoGeradoResponse r = service.resumirTexto("Texto curto sobre funções.", null);

        assertThat(r.conteudo()).isEqualTo("Resumo sobre funções.");
        assertThat(r.tagsSugeridas()).containsExactly("funções", "álgebra");
        assertThat(r.origem()).isEqualTo(OrigemResumo.IA_TEXTO);
        assertThat(r.chamadasIa()).isEqualTo(1);
        assertThat(r.blocosProcessados()).isEqualTo(1);
        assertThat(r.promptTokens()).isEqualTo(50);
        assertThat(r.replyTokens()).isEqualTo(20);
        verify(client).completar(contains("Texto curto sobre funções."), eq(1500));
    }

    @Test
    void textoLongoUsaMapReduceResumindoCadaBlocoEConsolidando() {
        when(client.completar(contains("é a parte"), eq(300))).thenReturn(new RespostaIa("- tópico", 10, 5));
        when(client.completar(contains("Una tudo"), eq(1500)))
                .thenReturn(new RespostaIa("Resumo final.\nTAGS: história", 30, 15));
        String texto = ("Parágrafo de estudo com conteúdo relevante sobre o tema. ".repeat(3) + "\n\n").repeat(4);

        ResumoGeradoResponse r = service.resumirTexto(texto, null);

        int blocos = TextChunker.dividir(texto, MAX_POR_BLOCO).size();
        assertThat(blocos).isGreaterThan(1);
        assertThat(r.blocosProcessados()).isEqualTo(blocos);
        assertThat(r.chamadasIa()).isEqualTo(blocos + 1);
        assertThat(r.conteudo()).isEqualTo("Resumo final.");
        assertThat(r.promptTokens()).isEqualTo(blocos * 10 + 30);
        assertThat(r.textoTruncado()).isFalse();
        verify(client, times(blocos)).completar(contains("é a parte"), eq(300));
    }

    @Test
    void textoMuitoGrandeEhLimitadoAoMaximoDeBlocos() {
        when(client.completar(contains("é a parte"), anyInt())).thenReturn(new RespostaIa("- t", 1, 1));
        when(client.completar(contains("Una tudo"), anyInt())).thenReturn(new RespostaIa("Final", 1, 1));
        String texto = "Frase de teste com várias palavras. ".repeat(200); // ~7.200 caracteres => muitos blocos

        ResumoGeradoResponse r = service.resumirTexto(texto, null);

        assertThat(r.textoTruncado()).isTrue();
        assertThat(r.blocosProcessados()).isEqualTo(props.maxBlocos());
    }

    @Test
    void gerarPorTemaIncluiOContextoDaAulaNoPrompt() {
        Aula aula = new Aula(new Disciplina("Matemática", null), "Aula 03 - Funções", 3, null);
        when(aulaService.obter(7L)).thenReturn(aula);
        when(client.completar(anyString(), anyInt())).thenReturn(new RespostaIa("Conteúdo\nTAGS: a", 1, 1));

        ResumoGeradoResponse r = service.gerarPorTema("Função afim", 7L);

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(client).completar(prompt.capture(), eq(1500));
        assertThat(prompt.getValue())
                .contains("Função afim")
                .contains("Disciplina: Matemática | Aula: Aula 03 - Funções")
                .contains("português do Brasil");
        assertThat(r.origem()).isEqualTo(OrigemResumo.IA_TEMA);
        assertThat(r.tagsSugeridas()).isEqualTo(List.of("a"));
    }

    @Test
    void cadaTrechoRecebeOContextoDaAulaEOFinalDoTrechoAnterior() {
        Aula aula = new Aula(new Disciplina("História", null), "Aula 05 - Revolução Francesa", 5, null);
        when(aulaService.obter(9L)).thenReturn(aula);
        when(client.completar(contains("é a parte"), anyInt())).thenReturn(new RespostaIa("### A\n- a", 1, 1));
        when(client.completar(contains("Una tudo"), anyInt())).thenReturn(new RespostaIa("Final", 1, 1));
        String texto = "Primeiro parágrafo termina com a frase MARCADOR_FIM_UM. ".repeat(3) + "\n\n"
                + "Segundo parágrafo com outro assunto importante para o estudo. ".repeat(3);

        service.resumirTexto(texto, 9L);

        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(client, times(3)).completar(prompts.capture(), anyInt());
        String parte1 = prompts.getAllValues().stream().filter(p -> p.contains("é a parte 1 de 2")).findFirst()
                .orElseThrow();
        String parte2 = prompts.getAllValues().stream().filter(p -> p.contains("é a parte 2 de 2")).findFirst()
                .orElseThrow();
        assertThat(parte1).contains("Disciplina: História").doesNotContain("o trecho anterior terminava assim");
        assertThat(parte2).contains("Disciplina: História")
                .contains("o trecho anterior terminava assim")
                .contains("MARCADOR_FIM_UM");
    }

    @Test
    void anotacoesGrandesSaoCondensadasEmGruposSemPerderOFinalDoMaterial() {
        Pattern numeroDaParte = Pattern.compile("é a parte (\\d+) de");
        when(client.completar(contains("é a parte"), anyInt())).thenAnswer(inv -> {
            Matcher m = numeroDaParte.matcher(inv.<String>getArgument(0));
            m.find();
            return new RespostaIa("### Parte" + m.group(1) + "\n- " + "x".repeat(45), 1, 1);
        });
        // a condensação devolve só os títulos recebidos, para conferirmos ordem e cobertura
        when(client.completar(contains("Una essas anotações"), anyInt())).thenAnswer(inv -> {
            String prompt = inv.getArgument(0);
            String corpo = prompt.substring(prompt.lastIndexOf("<<<INICIO>>>"));
            return new RespostaIa(Pattern.compile("### (Parte\\d)").matcher(corpo).results()
                    .map(r -> r.group(1)).collect(Collectors.joining(" ")), 1, 1);
        });
        when(client.completar(contains("Una tudo"), anyInt())).thenReturn(new RespostaIa("Final", 1, 1));
        String texto = ("Parágrafo de estudo com conteúdo relevante sobre o tema. ".repeat(3) + "\n\n").repeat(5);

        ResumoGeradoResponse r = service.resumirTexto(texto, null);

        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(client, times(1)).completar(prompts.capture(), eq(1500));
        String consolidacao = prompts.getValue();
        assertThat(consolidacao).contains("Parte1 Parte2 Parte3").contains("Parte4 Parte5");
        assertThat(consolidacao.indexOf("Parte1")).isLessThan(consolidacao.indexOf("Parte5"));
        verify(client, times(2)).completar(contains("Una essas anotações"), eq(300));
        assertThat(r.chamadasIa()).isEqualTo(5 + 2 + 1);
    }

    @Test
    void trechoSemConteudoDeEstudoFicaForaDaConsolidacao() {
        when(client.completar(contains("é a parte 1 de"), anyInt()))
                .thenReturn(new RespostaIa("**Sem conteúdo relevante.**", 1, 1));
        when(client.completar(contains("é a parte 2 de"), anyInt())).thenReturn(new RespostaIa("### B\n- b", 1, 1));
        when(client.completar(contains("Una tudo"), anyInt())).thenReturn(new RespostaIa("Final", 1, 1));
        String texto = "Sumário: capítulo um, capítulo dois, capítulo três e mais itens. ".repeat(3) + "\n\n"
                + "Segundo parágrafo com outro assunto importante para o estudo. ".repeat(3);

        service.resumirTexto(texto, null);

        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(client).completar(prompts.capture(), eq(1500));
        assertThat(prompts.getValue()).contains("### B").doesNotContainIgnoringCase("sem conteúdo relevante.**");
    }

    @Test
    void agruparJuntaItensConsecutivosRespeitandoOLimite() {
        List<List<String>> grupos = IaService.agrupar(List.of("a".repeat(40), "b".repeat(40), "c".repeat(40),
                "d".repeat(90)), 100);

        assertThat(grupos).extracting(List::size).containsExactly(2, 1, 1);
        assertThat(grupos.getFirst()).containsExactly("a".repeat(40), "b".repeat(40));
    }

    @Test
    void falhaDeUmBlocoPropagaAExcecaoDeDominio() {
        when(client.completar(anyString(), anyInt()))
                .thenThrow(new IaTimeoutException("timeout", null));
        String texto = "Frase de teste. ".repeat(40);

        assertThatThrownBy(() -> service.resumirTexto(texto, null)).isInstanceOf(IaTimeoutException.class);
    }
}

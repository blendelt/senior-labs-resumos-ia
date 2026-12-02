package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.aula.Aula;
import com.seniorlabs.resumos.aula.AulaService;
import com.seniorlabs.resumos.extracao.TextoNormalizer;
import com.seniorlabs.resumos.ia.ContentGeneratorClient.RespostaIa;
import com.seniorlabs.resumos.ia.IaDtos.ResumoGeradoResponse;
import com.seniorlabs.resumos.ia.RespostaResumoParser.ResumoGerado;
import com.seniorlabs.resumos.resumo.OrigemResumo;
import com.seniorlabs.resumos.shared.error.IaIndisponivelException;
import com.seniorlabs.resumos.shared.error.RequisicaoInvalidaException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Gera resumos com o Content Generator. Texto que cabe em uma chamada vai direto; texto longo passa por
 * map-reduce (blocos em paralelo, condensação se preciso, resumo final). O único corte é o limite de
 * blocos, sinalizado em {@code textoTruncado}.
 */
@Service
public class IaService {

    private static final Logger log = LoggerFactory.getLogger(IaService.class);

    /** Cada rodada de condensação ao menos divide pela metade o número de anotações, então 6 rodadas bastam. */
    private static final int MAX_RODADAS_CONDENSACAO = 6;
    private static final int CARACTERES_CONTINUIDADE = 500;
    static final String SEPARADOR_PARTES = "\n\n---\n\n";

    private final ContentGeneratorClient client;
    private final ContentGeneratorProperties props;
    private final AulaService aulaService;

    public IaService(ContentGeneratorClient client, ContentGeneratorProperties props, AulaService aulaService) {
        this.client = client;
        this.props = props;
        this.aulaService = aulaService;
    }

    public ResumoGeradoResponse resumirTexto(String texto, Long aulaId) {
        long inicio = System.currentTimeMillis();
        String contexto = contexto(aulaId);
        Acumulador acc = new Acumulador();

        List<String> blocos = TextChunker.dividir(texto, props.maxCaracteresPorBloco());
        if (blocos.isEmpty()) {
            throw new RequisicaoInvalidaException("O texto informado está vazio.");
        }
        boolean truncado = false;
        if (blocos.size() > props.maxBlocos()) {
            blocos = blocos.subList(0, props.maxBlocos());
            truncado = true;
        }
        int blocosOriginais = blocos.size();
        int palavras = blocos.stream().mapToInt(TextoNormalizer::contarPalavras).sum();

        RespostaIa respostaFinal;
        if (blocos.size() == 1) {
            respostaFinal = acc.registrar(client.completar(
                    PromptFactory.resumirTexto(blocos.getFirst(), contexto, palavras), props.maxTokensResumo()));
        } else {
            List<String> anotacoes = mapear(blocos, contexto, acc);
            String unidas = condensar(anotacoes, contexto, acc);
            respostaFinal = acc.registrar(client.completar(
                    PromptFactory.consolidar(unidas, contexto, palavras), props.maxTokensResumo()));
        }
        return montar(respostaFinal, OrigemResumo.IA_TEXTO, blocosOriginais, acc, truncado, inicio);
    }

    public ResumoGeradoResponse gerarPorTema(String tema, Long aulaId) {
        long inicio = System.currentTimeMillis();
        Acumulador acc = new Acumulador();
        RespostaIa resposta = acc.registrar(client.completar(PromptFactory.gerarPorTema(tema, contexto(aulaId)),
                props.maxTokensResumo()));
        return montar(resposta, OrigemResumo.IA_TEMA, 0, acc, false, inicio);
    }

    /** Etapa "map": anotações de cada bloco, na ordem original, sem os blocos que não têm conteúdo de estudo. */
    private List<String> mapear(List<String> blocos, String contexto, Acumulador acc) {
        List<String> prompts = new ArrayList<>(blocos.size());
        for (int i = 0; i < blocos.size(); i++) {
            String finalAnterior = i == 0 ? "" : TextChunker.finalDe(blocos.get(i - 1), CARACTERES_CONTINUIDADE);
            prompts.add(PromptFactory.resumirTrecho(blocos.get(i), i + 1, blocos.size(), contexto, finalAnterior,
                    TextoNormalizer.contarPalavras(blocos.get(i))));
        }
        List<String> anotacoes = textos(executarEmParalelo(prompts, acc));
        List<String> relevantes = anotacoes.stream().filter(IaService::temConteudo).toList();
        // se nenhum bloco foi considerado relevante, melhor consolidar tudo do que não gerar nada
        return relevantes.isEmpty() ? anotacoes : relevantes;
    }

    private String condensar(List<String> anotacoes, String contexto, Acumulador acc) {
        List<String> atuais = anotacoes;
        int limite = props.maxCaracteresPorBloco();
        for (int rodada = 1; rodada <= MAX_RODADAS_CONDENSACAO; rodada++) {
            if (String.join(SEPARADOR_PARTES, atuais).length() <= limite) {
                return rotular(atuais);
            }
            List<List<String>> grupos = agrupar(atuais, limite);
            if (grupos.size() == atuais.size()) {
                break; // cada anotação sozinha já passa do limite: condensar não reduziria nada
            }
            List<String> proximas = condensarRodada(grupos, contexto, acc);
            log.info("Condensação rodada {}: {} anotações -> {}", rodada, atuais.size(), proximas.size());
            atuais = proximas;
        }
        String unidas = String.join(SEPARADOR_PARTES, atuais);
        if (unidas.length() > limite) {
            // não corta o final do material: envia tudo e deixa o provedor decidir (erro claro se não couber)
            log.warn("Anotações ainda excedem o limite ({} > {} caracteres); enviando sem cortar",
                    unidas.length(), limite);
        }
        return rotular(atuais);
    }

    /** Uma rodada: grupos com várias anotações são condensados em paralelo; os de uma só seguem como estão. */
    private List<String> condensarRodada(List<List<String>> grupos, String contexto, Acumulador acc) {
        List<String> prompts = new ArrayList<>();
        for (int i = 0; i < grupos.size(); i++) {
            List<String> grupo = grupos.get(i);
            if (grupo.size() > 1) {
                prompts.add(PromptFactory.condensarAnotacoes(String.join(SEPARADOR_PARTES, grupo),
                        i + 1, grupos.size(), contexto));
            }
        }
        Iterator<String> condensadas = textos(executarEmParalelo(prompts, acc)).iterator();
        List<String> proximas = new ArrayList<>(grupos.size());
        for (List<String> grupo : grupos) {
            proximas.add(grupo.size() == 1 ? grupo.getFirst() : condensadas.next());
        }
        return proximas;
    }

    /**
     * Numera as partes ("[Parte 2 de 4]") para a consolidação. Sem isso, nos testes com o gateway real,
     * o modelo resumiu bem a primeira parte e deixou as demais de fora.
     */
    static String rotular(List<String> anotacoes) {
        List<String> rotuladas = new ArrayList<>(anotacoes.size());
        for (int i = 0; i < anotacoes.size(); i++) {
            rotuladas.add("[Parte " + (i + 1) + " de " + anotacoes.size() + "]\n" + anotacoes.get(i));
        }
        return String.join(SEPARADOR_PARTES, rotuladas);
    }

    static List<List<String>> agrupar(List<String> itens, int limite) {
        List<List<String>> grupos = new ArrayList<>();
        List<String> atual = new ArrayList<>();
        int tamanho = 0;
        for (String item : itens) {
            int acrescimo = atual.isEmpty() ? item.length() : SEPARADOR_PARTES.length() + item.length();
            if (!atual.isEmpty() && tamanho + acrescimo > limite) {
                grupos.add(atual);
                atual = new ArrayList<>();
                tamanho = 0;
                acrescimo = item.length();
            }
            atual.add(item);
            tamanho += acrescimo;
        }
        if (!atual.isEmpty()) {
            grupos.add(atual);
        }
        return grupos;
    }

    private List<RespostaIa> executarEmParalelo(List<String> prompts, Acumulador acc) {
        if (prompts.isEmpty()) {
            return List.of();
        }
        int threads = Math.max(1, Math.min(props.paralelismo(), prompts.size()));
        List<RespostaIa> respostas = new ArrayList<>(prompts.size());
        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            List<Future<RespostaIa>> futuros = new ArrayList<>();
            for (String prompt : prompts) {
                futuros.add(executor.submit(() -> client.completar(prompt, props.maxTokensParcial())));
            }
            for (Future<RespostaIa> futuro : futuros) {
                respostas.add(aguardar(futuro, futuros));
            }
        }
        respostas.forEach(acc::registrar);
        return respostas;
    }

    private static List<String> textos(List<RespostaIa> respostas) {
        return respostas.stream().map(RespostaIa::texto).toList();
    }

    private static boolean temConteudo(String anotacao) {
        // tolera variações como "Sem conteúdo relevante." ou "**(sem conteúdo relevante)**"
        String letras = anotacao.toLowerCase().replaceAll("[^\\p{L} ]", "").strip();
        String marcador = PromptFactory.SEM_CONTEUDO.toLowerCase().replaceAll("[^\\p{L} ]", "").strip();
        return !letras.isEmpty() && !letras.equals(marcador);
    }

    private static RespostaIa aguardar(Future<RespostaIa> futuro, List<Future<RespostaIa>> todos) {
        try {
            return futuro.get();
        } catch (ExecutionException e) {
            todos.forEach(f -> f.cancel(true)); // se um bloco falhou, não adianta esperar os demais
            if (e.getCause() instanceof RuntimeException re) {
                throw re;
            }
            throw new IaIndisponivelException("Falha ao resumir um trecho do texto.", e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            todos.forEach(f -> f.cancel(true));
            throw new IaIndisponivelException("Geração de resumo interrompida.", e);
        }
    }

    private ResumoGeradoResponse montar(RespostaIa resposta, OrigemResumo origem, int blocos, Acumulador acc,
                                        boolean truncado, long inicio) {
        ResumoGerado gerado = RespostaResumoParser.ler(resposta.texto());
        if (gerado.conteudo().isBlank()) {
            throw new IaIndisponivelException("O Content Generator não retornou conteúdo para o resumo.");
        }
        long duracao = System.currentTimeMillis() - inicio;
        log.info("Resumo {} gerado em {} ms ({} chamada(s), {} bloco(s))", origem, duracao, acc.chamadas, blocos);
        return new ResumoGeradoResponse(gerado.conteudo(), gerado.tags(), origem, blocos, acc.chamadas,
                acc.promptTokens, acc.replyTokens, truncado, duracao);
    }

    private String contexto(Long aulaId) {
        if (aulaId == null) {
            return null;
        }
        Aula aula = aulaService.obter(aulaId);
        return "Disciplina: " + aula.getDisciplina().getNome() + " | Aula: " + aula.getTitulo();
    }

    /** Soma de chamadas e tokens consumidos (útil para acompanhar custo). Usado em uma única thread. */
    private static final class Acumulador {
        private int chamadas;
        private int promptTokens;
        private int replyTokens;

        RespostaIa registrar(RespostaIa resposta) {
            chamadas++;
            promptTokens += resposta.promptTokens();
            replyTokens += resposta.replyTokens();
            return resposta;
        }
    }
}

package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.shared.error.IaIndisponivelException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;
import java.util.Map;

/** Implementação HTTP do {@link ContentGeneratorClient} para o endpoint "completions" da Senior. */
@Component
public class SeniorContentGeneratorClient implements ContentGeneratorClient {

    private static final Logger log = LoggerFactory.getLogger(SeniorContentGeneratorClient.class);
    private static final Duration ESPERA_ENTRE_TENTATIVAS = Duration.ofMillis(500);

    private final RestClient restClient;
    private final SeniorTokenProvider tokenProvider;
    private final ContentGeneratorProperties props;

    public SeniorContentGeneratorClient(RestClient contentGeneratorRestClient, SeniorTokenProvider tokenProvider,
                                        ContentGeneratorProperties props) {
        this.restClient = contentGeneratorRestClient;
        this.tokenProvider = tokenProvider;
        this.props = props;
    }

    @Override
    public RespostaIa completar(String prompt, int maxTokens) {
        Map<String, Object> corpo = Map.of(
                "prompt", prompt,
                "provider", props.provider(),
                "parameters", Map.of(
                        "max_tokens", maxTokens,
                        "temperature", props.temperature(),
                        "model", props.model()));

        long inicio = System.currentTimeMillis();
        CompletionsResponse resposta = enviarComNovasTentativas(corpo);

        if (resposta == null || resposta.text() == null || resposta.text().isBlank()) {
            throw new IaIndisponivelException("O Content Generator retornou uma resposta vazia.");
        }
        int replyTokens = valor(resposta.replyTokens());
        log.info("Content Generator respondeu em {} ms (promptTokens={}, replyTokens={})",
                System.currentTimeMillis() - inicio, resposta.promptTokens(), replyTokens);
        if (replyTokens >= maxTokens) {
            log.warn("A resposta atingiu o limite de {} tokens e provavelmente foi cortada", maxTokens);
        }
        return new RespostaIa(resposta.text().strip(), valor(resposta.promptTokens()), replyTokens);
    }

    /**
     * Repete a chamada em falhas transitórias (ver {@link ErrosIa#transitorio}), com espera crescente.
     * Em textos longos são dezenas de chamadas, e uma conexão derrubada não pode descartar todo o trabalho.
     */
    private CompletionsResponse enviarComNovasTentativas(Map<String, Object> corpo) {
        int tentativas = Math.max(1, props.tentativas());
        for (int tentativa = 1; ; tentativa++) {
            try {
                return enviarRenovandoToken(corpo);
            } catch (RestClientException e) {
                if (tentativa >= tentativas || !ErrosIa.transitorio(e)) {
                    throw ErrosIa.traduzir(e, "completions");
                }
                log.warn("Falha transitória no Content Generator (tentativa {} de {}): {}",
                        tentativa, tentativas, e.getMessage());
                esperar(ESPERA_ENTRE_TENTATIVAS.multipliedBy(tentativa));
            }
        }
    }

    private CompletionsResponse enviarRenovandoToken(Map<String, Object> corpo) {
        try {
            return enviar(corpo, tokenProvider.obterToken());
        } catch (HttpClientErrorException.Unauthorized e) {
            // token expirado/revogado antes do previsto: renova e tenta uma única vez
            log.info("Content Generator respondeu 401; renovando token e tentando novamente");
            tokenProvider.invalidar();
            return enviar(corpo, tokenProvider.obterToken());
        }
    }

    private static void esperar(Duration espera) {
        try {
            Thread.sleep(espera);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IaIndisponivelException("Geração de resumo interrompida.", e);
        }
    }

    private CompletionsResponse enviar(Map<String, Object> corpo, String token) {
        return restClient.post()
                .uri(props.completionsUrl())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .body(corpo)
                .retrieve()
                .body(CompletionsResponse.class);
    }

    private static int valor(Integer numero) {
        return numero == null ? 0 : numero;
    }

    record CompletionsResponse(String text, Integer promptTokens, Integer replyTokens) {
    }
}

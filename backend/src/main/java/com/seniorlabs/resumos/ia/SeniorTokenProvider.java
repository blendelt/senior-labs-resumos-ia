package com.seniorlabs.resumos.ia;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.seniorlabs.resumos.shared.error.IaIndisponivelException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Obtém o access_token da plataforma Senior (loginWithKey) e o mantém em cache até perto de expirar,
 * evitando um login a cada chamada de IA.
 */
@Component
public class SeniorTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(SeniorTokenProvider.class);
    private static final Duration MARGEM_RENOVACAO = Duration.ofSeconds(60);
    private static final long EXPIRACAO_PADRAO_SEGUNDOS = 1800;

    private final RestClient restClient;
    private final ContentGeneratorProperties props;
    private final ObjectMapper mapper;
    private final Clock clock;

    private String token;
    private Instant expiraEm = Instant.EPOCH;

    @Autowired
    public SeniorTokenProvider(RestClient contentGeneratorRestClient, ContentGeneratorProperties props,
                               ObjectMapper mapper) {
        this(contentGeneratorRestClient, props, mapper, Clock.systemUTC());
    }

    SeniorTokenProvider(RestClient restClient, ContentGeneratorProperties props, ObjectMapper mapper, Clock clock) {
        this.restClient = restClient;
        this.props = props;
        this.mapper = mapper;
        this.clock = clock;
    }

    public synchronized String obterToken() {
        if (token != null && clock.instant().isBefore(expiraEm.minus(MARGEM_RENOVACAO))) {
            return token;
        }
        autenticar();
        return token;
    }

    /** Descarta o token em cache (ex.: após receber 401). */
    public synchronized void invalidar() {
        token = null;
        expiraEm = Instant.EPOCH;
    }

    private void autenticar() {
        if (!props.credenciaisConfiguradas()) {
            throw new IaIndisponivelException("Content Generator não configurado: defina CONTENT_GENERATOR_ACCESS_KEY, "
                    + "CONTENT_GENERATOR_SECRET e CONTENT_GENERATOR_TENANT no arquivo .env.");
        }
        String corpo;
        try {
            corpo = restClient.post()
                    .uri(props.authUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "accessKey", props.accessKey(),
                            "secret", props.secret(),
                            "tenantName", props.tenantName()))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            throw ErrosIa.traduzir(e, "autenticação");
        }
        TokenLido lido = lerToken(corpo);
        this.token = lido.accessToken();
        this.expiraEm = clock.instant().plusSeconds(lido.expiraEmSegundos());
        log.info("Token do Content Generator obtido (expira em {}s)", lido.expiraEmSegundos());
    }

    /**
     * Aceita tanto {"access_token": ...} quanto o formato da plataforma Senior,
     * em que o token vem serializado dentro de {"jsonToken": "{\"access_token\": ...}"}.
     */
    TokenLido lerToken(String corpo) {
        try {
            JsonNode raiz = mapper.readTree(corpo == null ? "" : corpo);
            JsonNode tokenNode = raiz;
            if (raiz != null && raiz.hasNonNull("jsonToken")) {
                tokenNode = mapper.readTree(raiz.get("jsonToken").asText());
            }
            String accessToken = tokenNode == null ? null : tokenNode.path("access_token").asText(null);
            if (accessToken == null || accessToken.isBlank()) {
                throw new IaIndisponivelException("Resposta de autenticação do Content Generator sem access_token.");
            }
            long expiraEm = tokenNode.path("expires_in").asLong(EXPIRACAO_PADRAO_SEGUNDOS);
            return new TokenLido(accessToken, expiraEm > 0 ? expiraEm : EXPIRACAO_PADRAO_SEGUNDOS);
        } catch (JsonProcessingException e) {
            throw new IaIndisponivelException("Resposta de autenticação do Content Generator inválida.", e);
        }
    }

    record TokenLido(String accessToken, long expiraEmSegundos) {
    }
}

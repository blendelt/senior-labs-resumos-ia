package com.seniorlabs.resumos.ia;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.seniorlabs.resumos.ia.ContentGeneratorClient.RespostaIa;
import com.seniorlabs.resumos.shared.error.IaIndisponivelException;
import com.seniorlabs.resumos.shared.error.IaTimeoutException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Testa o cliente HTTP contra um servidor fake local (JDK HttpServer), cobrindo autenticação,
 * cache do token, renovação após 401, timeout e configuração ausente — sem chamar a API real.
 */
class SeniorContentGeneratorClientTest {

    private HttpServer servidor;
    private final AtomicInteger logins = new AtomicInteger();
    private final List<String> headersAuthorization = new CopyOnWriteArrayList<>();
    private final List<String> corposRecebidos = new CopyOnWriteArrayList<>();
    private volatile int respostasNaoAutorizadasRestantes;
    private volatile long atrasoCompletionsMs;
    private static final int CONEXAO_DERRUBADA = -1;
    private volatile int falhasRestantes;
    private volatile int statusDaFalha;

    @BeforeEach
    void subirServidor() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/login", troca -> {
            int n = logins.incrementAndGet();
            // formato da plataforma Senior: token serializado dentro de "jsonToken"
            responder(troca, 200, "{\"jsonToken\":\"{\\\"access_token\\\":\\\"token-" + n
                    + "\\\",\\\"expires_in\\\":3600}\"}");
        });
        servidor.createContext("/completions", troca -> {
            headersAuthorization.add(troca.getRequestHeaders().getFirst("Authorization"));
            corposRecebidos.add(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (respostasNaoAutorizadasRestantes > 0) {
                respostasNaoAutorizadasRestantes--;
                responder(troca, 401, "{\"message\":\"unauthorized\"}");
                return;
            }
            if (falhasRestantes > 0) {
                falhasRestantes--;
                if (statusDaFalha == CONEXAO_DERRUBADA) {
                    troca.close(); // fecha sem responder, como o gateway fez nos testes reais
                } else {
                    responder(troca, statusDaFalha, "{\"message\":\"falha\"}");
                }
                return;
            }
            dormir(atrasoCompletionsMs);
            responder(troca, 200, "{\"text\":\" Resumo gerado \",\"promptTokens\":12,\"replyTokens\":34}");
        });
        servidor.start();
    }

    @AfterEach
    void pararServidor() {
        servidor.stop(0);
    }

    @Test
    void autenticaEnviaOPromptComBearerEDevolveOTexto() {
        RespostaIa resposta = criarCliente(props("key"), Duration.ofSeconds(5)).completar("Resuma isto", 777);

        assertThat(resposta).isEqualTo(new RespostaIa("Resumo gerado", 12, 34));
        assertThat(headersAuthorization).containsExactly("Bearer token-1");
        assertThat(corposRecebidos.getFirst())
                .contains("\"prompt\":\"Resuma isto\"")
                .contains("\"provider\":\"AZURE_OPEN_AI\"")
                .contains("\"max_tokens\":777")
                .contains("\"model\":\"gpt-3.5-turbo\"");
    }

    @Test
    void reaproveitaOTokenEmCacheEntreChamadas() {
        ContentGeneratorClient cliente = criarCliente(props("key"), Duration.ofSeconds(5));

        cliente.completar("a", 10);
        cliente.completar("b", 10);

        assertThat(logins).hasValue(1);
    }

    @Test
    void renovaOTokenETentaDeNovoAoReceber401() {
        respostasNaoAutorizadasRestantes = 1;

        RespostaIa resposta = criarCliente(props("key"), Duration.ofSeconds(5)).completar("a", 10);

        assertThat(resposta.texto()).isEqualTo("Resumo gerado");
        assertThat(logins).hasValue(2);
        assertThat(headersAuthorization).containsExactly("Bearer token-1", "Bearer token-2");
    }

    @Test
    void dois401SeguidosViramErroDeIaIndisponivel() {
        respostasNaoAutorizadasRestantes = 2;

        assertThatThrownBy(() -> criarCliente(props("key"), Duration.ofSeconds(5)).completar("a", 10))
                .isInstanceOf(IaIndisponivelException.class)
                .hasMessageContaining("401");
    }

    @Test
    void tentaDeNovoQuandoOGatewayFicaIndisponivelPorUmMomento() {
        falhasRestantes = 2;
        statusDaFalha = 503;

        RespostaIa resposta = criarCliente(props("key"), Duration.ofSeconds(5)).completar("a", 10);

        assertThat(resposta.texto()).isEqualTo("Resumo gerado");
        assertThat(corposRecebidos).hasSize(3);
    }

    @Test
    void tentaDeNovoQuandoAConexaoEhDerrubada() {
        falhasRestantes = 1;
        statusDaFalha = CONEXAO_DERRUBADA;

        RespostaIa resposta = criarCliente(props("key"), Duration.ofSeconds(5)).completar("a", 10);

        assertThat(resposta.texto()).isEqualTo("Resumo gerado");
        assertThat(corposRecebidos).hasSize(2);
    }

    @Test
    void desisteDepoisDoTotalDeTentativas() {
        falhasRestantes = 5;
        statusDaFalha = 502;

        assertThatThrownBy(() -> criarCliente(props("key"), Duration.ofSeconds(5)).completar("a", 10))
                .isInstanceOf(IaIndisponivelException.class)
                .hasMessageContaining("502");
        assertThat(corposRecebidos).hasSize(3);
    }

    @Test
    void erroDoPedidoNaoEhRepetido() {
        falhasRestantes = 1;
        statusDaFalha = 400;

        assertThatThrownBy(() -> criarCliente(props("key"), Duration.ofSeconds(5)).completar("a", 10))
                .isInstanceOf(IaIndisponivelException.class)
                .hasMessageContaining("400");
        assertThat(corposRecebidos).hasSize(1);
    }

    @Test
    void respostaLentaViraTimeout() {
        atrasoCompletionsMs = 1_500;

        assertThatThrownBy(() -> criarCliente(props("key"), Duration.ofMillis(300)).completar("a", 10))
                .isInstanceOf(IaTimeoutException.class);
    }

    @Test
    void semCredenciaisInformaQueNaoEstaConfigurado() {
        assertThatThrownBy(() -> criarCliente(props(""), Duration.ofSeconds(5)).completar("a", 10))
                .isInstanceOf(IaIndisponivelException.class)
                .hasMessageContaining("não configurado");
        assertThat(logins).hasValue(0);
    }

    private ContentGeneratorProperties props(String accessKey) {
        String base = "http://127.0.0.1:" + servidor.getAddress().getPort();
        return new ContentGeneratorProperties(base + "/login", base + "/completions", accessKey, "secret",
                "tenant", "AZURE_OPEN_AI", "gpt-3.5-turbo", 0.4, 1500, 600,
                Duration.ofSeconds(2), Duration.ofSeconds(5), 8000, 40, 4, 3);
    }

    private static ContentGeneratorClient criarCliente(ContentGeneratorProperties props, Duration readTimeout) {
        RestClient restClient = RestClient.builder()
                .requestFactory(ContentGeneratorConfig.criarRequestFactory(Duration.ofSeconds(2), readTimeout))
                .build();
        SeniorTokenProvider tokenProvider = new SeniorTokenProvider(restClient, props, new ObjectMapper());
        return new SeniorContentGeneratorClient(restClient, tokenProvider, props);
    }

    private static void responder(HttpExchange troca, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().add("Content-Type", "application/json");
        troca.sendResponseHeaders(status, bytes.length);
        troca.getResponseBody().write(bytes);
        troca.close();
    }

    private static void dormir(long ms) {
        if (ms <= 0) {
            return;
        }
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

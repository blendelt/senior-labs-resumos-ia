package com.seniorlabs.resumos.support;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Banco real (PostgreSQL) para testes de integração — a busca full-text depende de recursos do Postgres,
 * então H2 não serviria. Por padrão sobe um container via Testcontainers; se a variável TEST_DB_URL
 * estiver definida, usa esse banco (útil em CI sem Docker).
 *
 * <p>Classes de teste que estendem esta devem usar
 * {@code @EnabledIf("com.seniorlabs.resumos.support.PostgresTestSupport#bancoDisponivel")}.
 */
public abstract class PostgresTestSupport {

    private static final String URL_EXTERNA = System.getenv("TEST_DB_URL");
    private static PostgreSQLContainer<?> container;

    public static boolean bancoDisponivel() {
        return URL_EXTERNA != null || DockerClientFactory.instance().isDockerAvailable();
    }

    @DynamicPropertySource
    static void configurarBanco(DynamicPropertyRegistry registry) {
        if (URL_EXTERNA != null) {
            registry.add("spring.datasource.url", () -> URL_EXTERNA);
            registry.add("spring.datasource.username", () -> envOu("TEST_DB_USER", "resumos"));
            registry.add("spring.datasource.password", () -> envOu("TEST_DB_PASSWORD", "resumos"));
            return;
        }
        synchronized (PostgresTestSupport.class) {
            if (container == null) {
                container = new PostgreSQLContainer<>("postgres:16-alpine");
                container.start(); // reaproveitado por todas as classes de teste; o Ryuk remove ao final
            }
        }
        registry.add("spring.datasource.url", container::getJdbcUrl);
        registry.add("spring.datasource.username", container::getUsername);
        registry.add("spring.datasource.password", container::getPassword);
    }

    private static String envOu(String nome, String padrao) {
        String valor = System.getenv(nome);
        return valor == null ? padrao : valor;
    }
}

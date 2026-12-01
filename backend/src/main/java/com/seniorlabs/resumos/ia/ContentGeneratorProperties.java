package com.seniorlabs.resumos.ia;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** Configuração do Senior Content Generator. As credenciais vêm do ambiente e nunca vão ao frontend. */
@ConfigurationProperties(prefix = "content-generator")
public record ContentGeneratorProperties(
        String authUrl,
        String completionsUrl,
        String accessKey,
        String secret,
        String tenantName,
        String provider,
        String model,
        double temperature,
        int maxTokensResumo,
        int maxTokensParcial,
        Duration connectTimeout,
        Duration readTimeout,
        int maxCaracteresPorBloco,
        int maxBlocos,
        int paralelismo,
        int tentativas) {

    public boolean credenciaisConfiguradas() {
        return naoVazio(accessKey) && naoVazio(secret) && naoVazio(tenantName);
    }

    private static boolean naoVazio(String valor) {
        return valor != null && !valor.isBlank();
    }
}

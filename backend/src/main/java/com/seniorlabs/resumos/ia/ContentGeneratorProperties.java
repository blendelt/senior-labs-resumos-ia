package com.seniorlabs.resumos.ia;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Configuração do Senior Content Generator. As credenciais vêm de variáveis de ambiente
 * e nunca são expostas ao frontend.
 *
 * @param maxCaracteresPorBloco tamanho máximo de texto enviado em uma única chamada
 * @param maxBlocos             limite de blocos processados por texto (controla custo e tempo)
 * @param paralelismo           quantos blocos são resumidos ao mesmo tempo
 * @param tentativas            total de tentativas por chamada em falhas transitórias (rede, 502/503/504, 429)
 */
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

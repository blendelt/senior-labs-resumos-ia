package com.seniorlabs.resumos.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI resumosOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Resumos de Aula API")
                .version("0.1.0")
                .description("Espaço de estudo (disciplinas, aulas e resumos) com extração de texto "
                        + "de arquivos e assistente de IA via Senior Content Generator."));
    }
}

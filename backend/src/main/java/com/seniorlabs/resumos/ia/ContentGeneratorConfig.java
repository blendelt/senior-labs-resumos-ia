package com.seniorlabs.resumos.ia;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class ContentGeneratorConfig {

    /** RestClient dedicado à integração, sempre com timeouts de conexão e de leitura. */
    @Bean
    public RestClient contentGeneratorRestClient(RestClient.Builder builder, ContentGeneratorProperties props) {
        return builder.requestFactory(criarRequestFactory(props.connectTimeout(), props.readTimeout())).build();
    }

    /**
     * Usa o HttpClient do JDK: diferente do HttpURLConnection, ele devolve o 401 normalmente
     * (sem HttpRetryException em requisições com corpo), o que permite renovar o token e tentar de novo.
     */
    static ClientHttpRequestFactory criarRequestFactory(Duration connectTimeout, Duration readTimeout) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(connectTimeout)
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(readTimeout);
        return factory;
    }
}

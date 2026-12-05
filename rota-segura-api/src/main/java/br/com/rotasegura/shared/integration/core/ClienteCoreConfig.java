package br.com.rotasegura.shared.integration.core;

import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * RestClient do CORE, separado do da PoC: sem o {@code SomenteGetInterceptor} (o CORE aceita escrita a partir da
 * Etapa 3) e sem token fixo (o {@link ClienteCore} põe o token de cada chamada).
 */
@Configuration
public class ClienteCoreConfig {

    @Bean
    RestClient coreRestClient(RestClient.Builder builder, ClienteCoreProperties props) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(props.connectTimeout())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(props.readTimeout());
        return builder.clone()
                .baseUrl(props.baseUrl())
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }
}

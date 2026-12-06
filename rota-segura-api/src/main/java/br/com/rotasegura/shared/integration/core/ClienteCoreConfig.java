package br.com.rotasegura.shared.integration.core;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.client.RestClient;

/**
 * RestClient do CORE, separado do da PoC: sem o {@code SomenteGetInterceptor} (o CORE aceita escrita a partir da
 * Etapa 3) e sem token fixo (o {@link ClienteCore} põe o token de cada chamada).
 */
@Configuration
public class ClienteCoreConfig {

    @Bean
    RestClient coreRestClient(RestClient.Builder builder, ClienteCoreProperties props, ObjectMapper objectMapper) {
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(props.connectTimeout())
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(props.readTimeout());
        return builder.clone()
                .baseUrl(props.baseUrl())
                .requestFactory(factory)
                .messageConverters(conversores -> conversores.replaceAll(c -> c instanceof MappingJackson2HttpMessageConverter
                        ? new MappingJackson2HttpMessageConverter(leitorDoCore(objectMapper)) : c))
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /**
     * O CORE (Laravel) manda {@code []} no lugar de um objeto ausente (ex.: {@code turma} sem a relação carregada):
     * lido como nulo. Campo novo no CORE é ignorado.
     */
    static ObjectMapper leitorDoCore(ObjectMapper base) {
        return base.copy()
                .enable(DeserializationFeature.ACCEPT_EMPTY_ARRAY_AS_NULL_OBJECT)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }
}

package br.com.rotasegura.shared.integration.core;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Acesso à API v1 do CORE. Tudo vem de variável de ambiente ou do application.yml.
 *
 * @param baseUrl      raiz da API, terminando em {@code /api/v1} (ex.: homologação)
 * @param tokenServico token de serviço usado enquanto o login ainda não vem do CORE (Etapa 1); vazio = sem token
 * @param maxPaginas   limite de páginas lidas ao buscar uma coleção inteira
 * @param porPagina    valor de {@code per_page} pedido ao CORE (o CORE aceita no máximo 100)
 */
@Validated
@ConfigurationProperties("rota-segura.core")
public record ClienteCoreProperties(
        @NotBlank String baseUrl,
        String tokenServico,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout,
        @Min(1) int maxPaginas,
        @Min(1) @Max(100) int porPagina) {
}

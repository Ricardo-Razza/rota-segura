package br.com.rotasegura.auth.web;

import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.CAMINHO_JWKS;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.EMISSOR;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.jwks;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.novaChave;
import static br.com.rotasegura.auth.web.TokensDoCoreFicticios.token;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.rotasegura.auth.application.EscopoService;
import br.com.rotasegura.auth.application.JwtDoCoreProperties;
import br.com.rotasegura.auth.domain.Escopo;
import br.com.rotasegura.auth.domain.Perfil;
import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import com.nimbusds.jose.jwk.RSAKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/** Token do CORE validado pelo JWKS (sem segredo compartilhado) e convertido pela ponte de perfis. */
class JwtDoCoreTest {

    @RegisterExtension
    static final WireMockExtension CORE = WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    private static final String SEGREDO_PROPRIO = "segredo-ficticio-do-login-antigo-com-32+caracteres";

    private static RSAKey chaveAtual;
    private static RSAKey chaveNova;
    private static RSAKey intrusa;

    private JwtDecoder decodificador;

    @BeforeAll
    static void gerarChaves() {
        chaveAtual = novaChave("core-1");
        chaveNova = novaChave("core-2");
        // Mesmo kid da chave do CORE, outra chave: assinatura que não confere.
        intrusa = novaChave("core-1");
    }

    @BeforeEach
    void montar() {
        CORE.stubFor(get(urlPathEqualTo(CAMINHO_JWKS)).willReturn(okJson(jwks(chaveAtual))));
        decodificador = decodificador(new JwtDoCoreProperties(EMISSOR, CORE.baseUrl() + CAMINHO_JWKS, "core"));
    }

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    private static JwtDecoder decodificador(JwtDoCoreProperties props) {
        SecretKeySpec chave = new SecretKeySpec(SEGREDO_PROPRIO.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        JwtDecoder proprio = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        return new DecodificadorDeTokens(proprio, DecodificadorDeTokens.doCore(props));
    }

    private Escopo escopoDe(Jwt jwt) {
        SecurityContextHolder.getContext().setAuthentication(SecurityConfig.conversorDePerfil().convert(jwt));
        return new EscopoService().atual();
    }

    @Test
    void aceitaOTokenDoCoreEPassaPelaPonteDePerfis() {
        Jwt jwt = decodificador.decode(token(chaveAtual));

        assertThat(SecurityConfig.conversorDePerfil().convert(jwt).getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_DIRETOR", "PERM_alunos.ver", "PERM_frequencia.ver");
        Escopo escopo = escopoDe(jwt);
        assertThat(escopo.usuarioId()).isEqualTo(42L);
        assertThat(escopo.perfil()).isEqualTo(Perfil.DIRETOR);
        assertThat(escopo.escolas()).containsExactlyInAnyOrder(3L, 5L);
        assertThat(escopo.podeVerEscola(3L)).isTrue();
        assertThat(escopo.podeVerEscola(4L)).isFalse();
    }

    @Test
    void comMaisDeUmPerfilValeOMaisAmplo() {
        Jwt jwt = decodificador.decode(token(chaveAtual,
                c -> c.claim("perfis", List.of("monitor_onibus", "secretaria"))));

        assertThat(escopoDe(jwt).perfil()).isEqualTo(Perfil.SECRETARIA);
        assertThat(escopoDe(jwt).podeVerEscola(99L)).isTrue();
    }

    @Test
    void monitorDoCoreFicaRestritoAsEscolasDoToken() {
        Jwt jwt = decodificador.decode(token(chaveAtual, c -> c.claim("perfis", List.of("monitor_onibus"))
                .claim("escolas", List.of(3))));

        Escopo escopo = escopoDe(jwt);
        assertThat(escopo.perfil()).isEqualTo(Perfil.MONITOR);
        assertThat(escopo.podeVerEscola(3L)).isTrue();
        assertThat(escopo.podeVerEscola(5L)).isFalse();
        // O CORE não liga monitor a veículo: veículo avulso fica fora.
        assertThat(escopo.podeVerVeiculo(7L)).isFalse();
        record Item(Long escola, Long veiculo) {
        }
        assertThat(escopo.filtrar(List.of(new Item(3L, 7L), new Item(5L, 8L)), Item::escola, Item::veiculo))
                .containsExactly(new Item(3L, 7L));
    }

    @Test
    void aceitaAChaveAnteriorEANovaDuranteATroca() {
        CORE.stubFor(get(urlPathEqualTo(CAMINHO_JWKS)).willReturn(okJson(jwks(chaveAtual, chaveNova))));
        JwtDecoder decodificador = decodificador(new JwtDoCoreProperties(EMISSOR, CORE.baseUrl() + CAMINHO_JWKS, "core"));

        assertThat(decodificador.decode(token(chaveAtual)).getSubject()).isEqualTo("42");
        assertThat(decodificador.decode(token(chaveNova)).getSubject()).isEqualTo("42");
    }

    @Test
    void recusaTokenVencido() {
        Instant antes = Instant.now().minus(Duration.ofMinutes(30));
        String vencido = token(chaveAtual, c -> c.issueTime(Date.from(antes)).notBeforeTime(Date.from(antes))
                .expirationTime(Date.from(antes.plus(Duration.ofMinutes(15)))));

        assertThatThrownBy(() -> decodificador.decode(vencido)).isInstanceOf(JwtException.class);
    }

    @Test
    void recusaAssinaturaQueNaoConfereComOJwks() {
        assertThatThrownBy(() -> decodificador.decode(token(intrusa))).isInstanceOf(JwtException.class);
    }

    @Test
    void recusaChaveQueNaoEstaNoJwks() {
        assertThatThrownBy(() -> decodificador.decode(token(novaChave("core-9")))).isInstanceOf(JwtException.class);
    }

    @Test
    void recusaOutroEmissorOutraAudienciaOutroTipoEPerfilDesconhecido() {
        assertThatThrownBy(() -> decodificador.decode(token(chaveAtual, c -> c.issuer("https://outro.invalid"))))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decodificador.decode(token(chaveAtual, c -> c.audience(List.of("transporte")))))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decodificador.decode(token(chaveAtual, c -> c.claim("tipo", "responsavel"))))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decodificador.decode(token(chaveAtual, c -> c.claim("perfis", List.of("motorista")))))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void recusaTokenMalformadoESemAssinatura() {
        assertThatThrownBy(() -> decodificador.decode("isto-nao-e-um-jwt")).isInstanceOf(BadJwtException.class);
        String semAssinatura = "eyJhbGciOiJub25lIn0.eyJzdWIiOiI0MiJ9.";
        assertThatThrownBy(() -> decodificador.decode(semAssinatura)).isInstanceOf(BadJwtException.class);
    }

    @Test
    void semJwksConfiguradoOTokenDoCoreNaoEntra() {
        JwtDecoder soProprio = decodificador(new JwtDoCoreProperties(null, null, "core"));

        assertThatThrownBy(() -> soProprio.decode(token(chaveAtual))).isInstanceOf(BadJwtException.class);
    }

    @Test
    void oTokenDoLoginAntigoContinuaValendoNaTransicao() {
        SecretKeySpec chave = new SecretKeySpec(SEGREDO_PROPRIO.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        Instant agora = Instant.now();
        String antigo = new NimbusJwtEncoder(new ImmutableSecret<>(chave)).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("rota-segura").subject("7").issuedAt(agora)
                        .expiresAt(agora.plusSeconds(600)).claim("perfil", "GESTAO")
                        .claim("escolas", List.of()).claim("veiculos", List.of()).build())).getTokenValue();

        Jwt jwt = decodificador.decode(antigo);

        assertThat(escopoDe(jwt).perfil()).isEqualTo(Perfil.GESTAO);
        assertThat(escopoDe(jwt).usuarioId()).isEqualTo(7L);
    }

    @Test
    void jwksSemEmissorNaoSobe() {
        assertThatThrownBy(() -> new JwtDoCoreProperties(" ", "https://core.invalid/jwks.json", "core"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("emissor");
    }
}

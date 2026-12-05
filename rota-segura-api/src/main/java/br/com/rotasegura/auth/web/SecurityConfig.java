package br.com.rotasegura.auth.web;

import br.com.rotasegura.auth.application.AuthProperties;
import br.com.rotasegura.auth.application.JwtDoCoreProperties;
import br.com.rotasegura.auth.application.PonteDePerfisCore;
import br.com.rotasegura.auth.application.TokenService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/** Segurança do painel: JWT sem sessão, CORS restrito e cabeçalhos de segurança. */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    static final String[] ROTAS_PUBLICAS = {
            "/api/v1/auth/login", "/api/v1/auth/refresh", "/api/v1/auth/logout",
            "/actuator/health", "/actuator/health/**",
            "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"
    };

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ProblemaDeSegurancaHandler problema)
            throws Exception {
        http
                // API sem sessão e sem cookie de autenticação: o acesso é por Bearer token.
                // O único cookie (refresh) é SameSite=Strict e restrito a /api/v1/auth.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> {
                })
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(ROTAS_PUBLICAS).permitAll()
                        .requestMatchers("/actuator/metrics", "/actuator/metrics/**", "/actuator/info").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(conversorDePerfil()))
                        .authenticationEntryPoint(problema)
                        .accessDeniedHandler(problema))
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint(problema)
                        .accessDeniedHandler(problema))
                .headers(cabecalhos -> cabecalhos
                        .contentSecurityPolicy(csp -> csp.policyDirectives(
                                "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; "
                                        + "frame-ancestors 'none'"))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER))
                        .frameOptions(frame -> frame.deny())
                        .permissionsPolicyHeader(permissoes -> permissoes.policy(
                                "geolocation=(), camera=(), microphone=()"))
                        // Cabeçalhos gravados já na entrada, na thread da requisição. Sem isso, nas exportações em
                        // streaming o primeiro flush (outra thread) e o fim da cadeia de filtros gravam os mesmos
                        // cabeçalhos ao mesmo tempo na resposta, que não é thread-safe.
                        .withObjectPostProcessor(new ObjectPostProcessor<HeaderWriterFilter>() {
                            @Override
                            public <O extends HeaderWriterFilter> O postProcess(O filtro) {
                                filtro.setShouldWriteHeadersEagerly(true);
                                return filtro;
                            }
                        }));
        return http.build();
    }

    /**
     * O perfil vira a autoridade ROLE_<PERFIL>: no token antigo, pelo claim "perfil"; no do CORE, pela ponte de
     * perfis. As permissões do CORE viram PERM_<permissao> (usadas a partir do card de permissões).
     */
    static JwtAuthenticationConverter conversorDePerfil() {
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(jwt -> {
            if (PonteDePerfisCore.ehDoCore(jwt)) {
                List<GrantedAuthority> autoridades = new ArrayList<>();
                PonteDePerfisCore.perfil(jwt).ifPresent(p -> autoridades.add(new SimpleGrantedAuthority("ROLE_" + p)));
                PonteDePerfisCore.permissoes(jwt).forEach(p -> autoridades.add(new SimpleGrantedAuthority("PERM_" + p)));
                return autoridades;
            }
            String perfil = jwt.getClaimAsString(TokenService.CLAIM_PERFIL);
            return perfil == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + perfil));
        });
        return conversor;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(AuthProperties props) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(props.corsOrigens());
        cors.setAllowedMethods(List.of("GET", "POST", "PATCH", "OPTIONS"));
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, "Last-Event-ID"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/api/**", cors);
        return fonte;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    JwtEncoder jwtEncoder(AuthProperties props) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chave(props)));
    }

    /** Token do login antigo (HS256) e, com o JWKS configurado, o do CORE (RS256). */
    @Bean
    JwtDecoder jwtDecoder(AuthProperties props, JwtDoCoreProperties core) {
        JwtDecoder proprio = NimbusJwtDecoder.withSecretKey(chave(props)).macAlgorithm(MacAlgorithm.HS256).build();
        return new DecodificadorDeTokens(proprio, DecodificadorDeTokens.doCore(core));
    }

    private static SecretKey chave(AuthProperties props) {
        return new SecretKeySpec(props.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}

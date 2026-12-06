package br.com.rotasegura.auth.application;

import br.com.rotasegura.auth.domain.Perfil;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Ponte temporária entre os perfis do CORE e o enum {@link Perfil} do painel (decisão de 2026-12-05). Único lugar
 * que conhece os códigos de perfil do CORE; sai no card "Menu e rotas por permissão", quando as regras passam a
 * olhar as permissões do token.
 * <ul>
 *   <li>{@code admin_rede} → ADMIN; {@code secretaria} → SECRETARIA (rede inteira);</li>
 *   <li>{@code gestor_escolar} → DIRETOR, restrito às escolas do token;</li>
 *   <li>{@code monitor_onibus} → MONITOR. O CORE liga o monitor a escolas, não a veículos: ele fica restrito às
 *   escolas do token (ver {@code Escopo}).</li>
 * </ul>
 * Com mais de um perfil no token vale o mais amplo.
 */
public final class PonteDePerfisCore {

    public static final String CLAIM_PERFIS = "perfis";
    public static final String CLAIM_ESCOLAS = "escolas";
    public static final String CLAIM_PERMISSOES = "permissoes";
    public static final String CLAIM_TIPO = "tipo";
    /** {@code tipo} dos tokens de gestão (o de responsável é outro e não entra no painel). */
    public static final String TIPO_GESTAO = "gestao";

    private static final Map<String, Perfil> PONTE = Map.of(
            "admin_rede", Perfil.ADMIN,
            "secretaria", Perfil.SECRETARIA,
            "gestor_escolar", Perfil.DIRETOR,
            "monitor_onibus", Perfil.MONITOR);
    private static final List<Perfil> DO_MAIS_AMPLO = List.of(Perfil.ADMIN, Perfil.SECRETARIA, Perfil.DIRETOR,
            Perfil.MONITOR);

    private PonteDePerfisCore() {
    }

    /** Token emitido pelo CORE (e não pelo login antigo do painel). */
    public static boolean ehDoCore(Jwt jwt) {
        // getIssuer() exige URL; o emissor do login antigo é só "rota-segura".
        String emissor = jwt.getClaimAsString("iss");
        return emissor != null && !TokenService.EMISSOR.equals(emissor);
    }

    /** Perfil do painel para os perfis do CORE no token; vazio se nenhum for conhecido. */
    public static Optional<Perfil> perfil(Jwt jwt) {
        Set<Perfil> traduzidos = textos(jwt.getClaim(CLAIM_PERFIS)).stream()
                .map(PONTE::get)
                .filter(p -> p != null)
                .collect(Collectors.toSet());
        return DO_MAIS_AMPLO.stream().filter(traduzidos::contains).findFirst();
    }

    /** Permissões do CORE no token (ex.: {@code frequencia.ver}). */
    public static List<String> permissoes(Jwt jwt) {
        return textos(jwt.getClaim(CLAIM_PERMISSOES));
    }

    private static List<String> textos(Object valor) {
        if (!(valor instanceof Collection<?> colecao)) {
            return List.of();
        }
        return colecao.stream().filter(String.class::isInstance).map(String.class::cast).toList();
    }
}

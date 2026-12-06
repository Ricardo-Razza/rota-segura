package br.com.rotasegura.shared.integration.core.dominio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Valores de domínio que o CORE enviou e o painel não conhece. É a pendência de configuração que vira alerta
 * (regra {@code ValorDoCoreDesconhecido}). Guarda só o domínio e o valor já higienizado, nunca o registro inteiro.
 */
@Component
public class PendenciasDeDominioCore {

    /** Limite de pares guardados: um CORE com valores sempre novos não pode crescer a memória sem fim. */
    static final int MAXIMO = 100;
    static final int TAMANHO_MAXIMO_VALOR = 20;

    private final Clock relogio;
    private final Map<String, Pendencia> pendencias = new ConcurrentHashMap<>();

    public PendenciasDeDominioCore(Clock relogio) {
        this.relogio = relogio;
    }

    /**
     * @param dominio     nome curto do domínio (ex.: {@code calendario.tipo})
     * @param ocorrencias quantas vezes o valor apareceu desde o primeiro registro
     */
    public record Pendencia(String dominio, String valor, Instant primeiraVez, Instant ultimaVez, long ocorrencias) {
    }

    void registrar(String dominio, String valorRecebido) {
        String valor = higienizar(valorRecebido);
        Instant agora = relogio.instant();
        String chave = dominio + '\u0000' + valor;
        if (!pendencias.containsKey(chave) && pendencias.size() >= MAXIMO) {
            return;
        }
        pendencias.merge(chave, new Pendencia(dominio, valor, agora, agora, 1),
                (antiga, nova) -> new Pendencia(dominio, valor, antiga.primeiraVez(), agora,
                        antiga.ocorrencias() + 1));
    }

    /** Pendências vistas dentro do período, da mais recente para a mais antiga. */
    public List<Pendencia> vistasNosUltimos(Duration periodo) {
        Instant limite = relogio.instant().minus(periodo);
        return pendencias.values().stream()
                .filter(p -> !p.ultimaVez().isBefore(limite))
                .sorted(Comparator.comparing(Pendencia::ultimaVez).reversed()
                        .thenComparing(Pendencia::dominio).thenComparing(Pendencia::valor))
                .toList();
    }

    /** Descarta tudo (testes e recarga manual). */
    public void limpar() {
        pendencias.clear();
    }

    /**
     * O valor entra em log e na mensagem do alerta: só letras, dígitos, {@code _ . -}, até 20 caracteres. Um valor
     * de domínio legítimo cabe nisso; qualquer outra coisa (que poderia ser dado pessoal em campo errado) é mascarada.
     */
    static String higienizar(String valor) {
        String limpo = valor.strip().replaceAll("[^A-Za-z0-9_.\\-]", "?");
        return limpo.length() <= TAMANHO_MAXIMO_VALOR ? limpo : limpo.substring(0, TAMANHO_MAXIMO_VALOR) + "…";
    }
}

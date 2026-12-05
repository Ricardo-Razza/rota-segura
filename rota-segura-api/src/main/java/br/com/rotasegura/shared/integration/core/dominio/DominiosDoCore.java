package br.com.rotasegura.shared.integration.core.dominio;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Único lugar onde os valores de domínio do CORE (minúsculos, ex.: {@code sabado_letivo}) viram os enums do painel.
 * <p>
 * A comparação é exata, sem ignorar maiúsculas e sem aproximação: valor desconhecido nunca é classificado por
 * palpite. Ele é registrado como pendência de configuração (vira alerta) e o chamador recebe vazio para ignorar o
 * registro, a mesma regra do {@code tipo_de_uso_dispositivo_id} da PoC.
 */
@Component
public class DominiosDoCore {

    private static final Logger log = LoggerFactory.getLogger(DominiosDoCore.class);

    private final PendenciasDeDominioCore pendencias;
    private final Map<Class<?>, Map<String, ?>> tabelas = new ConcurrentHashMap<>();

    public DominiosDoCore(PendenciasDeDominioCore pendencias) {
        this.pendencias = pendencias;
    }

    /**
     * @param valor como veio do CORE; nulo ou em branco é "campo ausente" e não gera pendência
     * @return a constante correspondente, ou vazio se o valor estiver ausente ou for desconhecido
     */
    public <E extends Enum<E> & ValorDoCore> Optional<E> ler(Class<E> tipo, String valor) {
        if (valor == null || valor.isBlank()) {
            return Optional.empty();
        }
        E encontrado = tabela(tipo).get(valor.strip());
        if (encontrado != null) {
            return Optional.of(encontrado);
        }
        String dominio = tipo.getEnumConstants()[0].dominio();
        pendencias.registrar(dominio, valor);
        log.warn("Valor de domínio desconhecido vindo do CORE; registro ignorado. dominio={} valor={}",
                dominio, PendenciasDeDominioCore.higienizar(valor));
        return Optional.empty();
    }

    /** O valor a enviar ao CORE (escritas da Etapa 3). */
    public static String paraCore(ValorDoCore valor) {
        return valor.valorNoCore();
    }

    @SuppressWarnings("unchecked")
    private <E extends Enum<E> & ValorDoCore> Map<String, E> tabela(Class<E> tipo) {
        return (Map<String, E>) tabelas.computeIfAbsent(tipo, t -> java.util.Arrays.stream(tipo.getEnumConstants())
                .collect(Collectors.toUnmodifiableMap(ValorDoCore::valorNoCore, e -> e)));
    }
}

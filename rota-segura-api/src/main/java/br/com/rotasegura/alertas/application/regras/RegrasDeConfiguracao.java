package br.com.rotasegura.alertas.application.regras;

import br.com.rotasegura.alertas.application.ContextoAvaliacao;
import br.com.rotasegura.alertas.application.RegraAlerta;
import br.com.rotasegura.alertas.domain.EntidadeAlerta;
import br.com.rotasegura.alertas.domain.Ocorrencia;
import br.com.rotasegura.alertas.domain.TipoAlerta;
import br.com.rotasegura.jornada.domain.Severidade;
import br.com.rotasegura.shared.integration.core.dominio.PendenciasDeDominioCore;
import br.com.rotasegura.shared.integration.core.dominio.PendenciasDeDominioCore.Pendencia;
import java.time.Duration;
import java.util.List;
import org.springframework.stereotype.Component;

/** Regras sobre a configuração do próprio painel. */
public final class RegrasDeConfiguracao {

    private RegrasDeConfiguracao() {
    }

    /**
     * Valor de domínio do CORE sem mapeamento (ex.: um tipo de dia novo): os registros com ele estão sendo ignorados.
     * Fica aberto enquanto o valor aparecer nas últimas 24 h. Sem escola: só quem vê a rede inteira recebe.
     */
    @Component
    public static class ValorDoCoreDesconhecido implements RegraAlerta {

        static final Duration PERIODO = Duration.ofHours(24);

        private final PendenciasDeDominioCore pendencias;

        public ValorDoCoreDesconhecido(PendenciasDeDominioCore pendencias) {
            this.pendencias = pendencias;
        }

        @Override
        public List<Ocorrencia> avaliar(ContextoAvaliacao ctx) {
            return pendencias.vistasNosUltimos(PERIODO).stream()
                    .map(p -> ocorrencia(p, ctx.janelaDoDia()))
                    .toList();
        }

        private static Ocorrencia ocorrencia(Pendencia p, String janela) {
            String vezes = p.ocorrencias() == 1 ? "1 vez" : p.ocorrencias() + " vezes";
            String mensagem = "O cadastro enviou o valor \"" + p.valor() + "\" em " + p.dominio()
                    + ", que o painel não conhece (" + vezes + "). Os registros com esse valor estão sendo ignorados"
                    + " até o painel ser atualizado.";
            return new Ocorrencia(TipoAlerta.VALOR_DE_DOMINIO_DESCONHECIDO, Severidade.ATENCAO,
                    EntidadeAlerta.CONFIGURACAO, p.dominio() + ":" + p.valor(), p.dominio(), janela, mensagem,
                    null, null);
        }
    }
}

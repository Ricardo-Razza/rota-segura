package br.com.rotasegura.dashboard.application;

import br.com.rotasegura.alertas.application.CicloDeOperacao;
import br.com.rotasegura.dashboard.integration.IndicadoresDoCore;
import br.com.rotasegura.jornada.application.JornadaService;
import br.com.rotasegura.shared.application.CentralDeEventos;
import br.com.rotasegura.shared.integration.core.recurso.IndicadoresDiaCoreDto;
import br.com.rotasegura.shared.integration.fonte.FontesDeDadosProperties;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Tempo real do dashboard com a presença no CORE: o CORE não avisa quando algo muda, então o painel consulta
 * {@code /indicadores/dia} de tempos em tempos e, quando o resultado muda, publica o mesmo
 * {@code presenca.atualizada} que a jornada da PoC publica. Assim o Angular recarrega sem saber da fonte.
 */
@Component
public class IndicadoresAoVivo {

    private static final Logger LOG = LoggerFactory.getLogger(IndicadoresAoVivo.class);

    private final FontesDeDadosProperties fontes;
    private final IndicadoresDoCore indicadores;
    private final JornadaService jornadas;
    private final CentralDeEventos eventos;
    private IndicadoresDiaCoreDto ultimo;

    public IndicadoresAoVivo(FontesDeDadosProperties fontes, IndicadoresDoCore indicadores, JornadaService jornadas,
                             CentralDeEventos eventos) {
        this.fontes = fontes;
        this.indicadores = indicadores;
        this.jornadas = jornadas;
        this.eventos = eventos;
    }

    @Scheduled(initialDelayString = "PT20S", fixedDelayString = "${rota-segura.dashboard.intervalo-core:60s}")
    public void verificar() {
        if (fontes.presencaDisponivel()) {
            return;
        }
        try {
            // Fora de requisição vale o token de serviço (toda a rede); o evento não leva dado de aluno.
            IndicadoresDiaCoreDto atual = indicadores.dia(jornadas.hoje(), null).valor();
            if (ultimo != null && !ultimo.equals(atual)) {
                eventos.publicar(CicloDeOperacao.EVENTO_PRESENCA, Map.of("data", jornadas.hoje().toString()), null, null, false);
            }
            ultimo = atual;
        } catch (RuntimeException e) {
            // Só o tipo: a mensagem pode carregar dado da API.
            LOG.warn("Consulta dos indicadores do CORE falhou; tenta no próximo ciclo. motivo={}",
                    e.getClass().getSimpleName());
        }
    }
}

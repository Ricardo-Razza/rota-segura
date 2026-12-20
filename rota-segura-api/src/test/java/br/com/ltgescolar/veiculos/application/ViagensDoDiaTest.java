package br.com.ltgescolar.veiculos.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.ltgescolar.auth.application.AuditoriaService;
import br.com.ltgescolar.auth.application.EscopoService;
import br.com.ltgescolar.auth.domain.AcaoAuditoria;
import br.com.ltgescolar.auth.domain.Escopo;
import br.com.ltgescolar.dispositivos.integration.FonteDeDispositivos;
import br.com.ltgescolar.jornada.application.JornadaProperties;
import br.com.ltgescolar.jornada.application.JornadaService;
import br.com.ltgescolar.presenca.application.CalendarioLetivo;
import br.com.ltgescolar.shared.erro.RecursoNaoEncontradoException;
import br.com.ltgescolar.shared.erro.RequisicaoInvalidaException;
import br.com.ltgescolar.shared.integration.ColecaoPaginada;
import br.com.ltgescolar.shared.integration.ResultadoCache;
import br.com.ltgescolar.veiculos.application.HistoricoDeRotasService.ViagensDoDia;
import br.com.ltgescolar.veiculos.domain.PontoRastroSalvoRepository;
import br.com.ltgescolar.veiculos.integration.FonteDeVeiculos;
import br.com.ltgescolar.veiculos.integration.VeiculoDto;
import br.com.ltgescolar.veiculos.integration.ViagemDto;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Viagens do dia pelo rastreador, com dados fictícios. */
class ViagensDoDiaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 3, 10);
    private static final Instant AGORA = Instant.parse("2026-03-10T10:10:00Z");

    private final FonteDeVeiculos veiculos = mock(FonteDeVeiculos.class);
    private final AuditoriaService auditoria = mock(AuditoriaService.class);
    private HistoricoDeRotasService service;

    @BeforeEach
    void preparar() {
        JornadaService jornadas = mock(JornadaService.class);
        when(jornadas.hoje()).thenReturn(HOJE);
        JornadaProperties jornada = mock(JornadaProperties.class);
        when(jornada.zona()).thenReturn(ZoneId.of("America/Sao_Paulo"));
        RotasProperties rotas = mock(RotasProperties.class);
        when(rotas.cache()).thenReturn(Duration.ofMinutes(1));
        EscopoService escopo = mock(EscopoService.class);
        when(escopo.atual()).thenReturn(Escopo.sistema());
        when(veiculos.listarTodos()).thenReturn(new ResultadoCache<>(new ColecaoPaginada<>(List.of(
                new VeiculoDto("8", "BBB0B08", "Marca", "Modelo", "R-8", null, "Branco", "P-08")), 1, false),
                AGORA, false));
        service = new HistoricoDeRotasService(mock(PontoRastroSalvoRepository.class), jornadas,
                mock(CalendarioLetivo.class), mock(FonteDeDispositivos.class), veiculos, escopo, auditoria,
                mock(RastreamentoProperties.class), rotas, jornada);
    }

    @Test
    void pedeODiaInteiroNoFusoDaEscolaEDevolveEmOrdem() {
        when(veiculos.viagens(8, OffsetDateTime.parse("2026-03-09T00:00:00-03:00"),
                OffsetDateTime.parse("2026-03-10T00:00:00-03:00")))
                .thenReturn(new ResultadoCache<>(List.of(
                        new ViagemDto(Instant.parse("2026-03-09T15:00:00Z"), null, null, null, null, null),
                        new ViagemDto(Instant.parse("2026-03-09T09:50:00Z"), Instant.parse("2026-03-09T10:08:00Z"),
                                1080L, 7400.0, 24.6, 52.0)), AGORA, true));

        ViagensDoDia dia = service.viagens(8, HOJE.minusDays(1));

        assertThat(dia.desatualizado()).isTrue();
        assertThat(dia.viagens()).hasSize(2);
        assertThat(dia.viagens().getFirst().partida()).isEqualTo(LocalDateTime.of(2026, 3, 9, 6, 50));
        assertThat(dia.viagens().getFirst().chegada()).isEqualTo(LocalDateTime.of(2026, 3, 9, 7, 8));
        assertThat(dia.viagens().getLast().chegada()).as("não informado fica nulo, não zero").isNull();
        verify(auditoria).registrar(AcaoAuditoria.ACESSO_LOCAL_EMBARQUE, "veiculo", 8L);
    }

    @Test
    void recusaDiaFuturoEVeiculoInexistenteSemConsultarORastreador() {
        assertThatThrownBy(() -> service.viagens(8, HOJE.plusDays(1))).isInstanceOf(RequisicaoInvalidaException.class);
        assertThatThrownBy(() -> service.viagens(99, HOJE)).isInstanceOf(RecursoNaoEncontradoException.class);
        verify(veiculos, never()).viagens(anyLong(), any(), any());
        verifyNoInteractions(auditoria);
    }
}

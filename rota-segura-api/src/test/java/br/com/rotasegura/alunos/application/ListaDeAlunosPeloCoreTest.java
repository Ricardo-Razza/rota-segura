package br.com.rotasegura.alunos.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.rotasegura.auth.application.EscopoService;
import br.com.rotasegura.auth.domain.Escopo;
import br.com.rotasegura.auth.domain.Perfil;
import br.com.rotasegura.dashboard.application.DashboardProperties;
import br.com.rotasegura.jornada.application.JornadaService;
import br.com.rotasegura.jornada.application.JornadaService.Base;
import br.com.rotasegura.shared.integration.fonte.Fonte;
import br.com.rotasegura.shared.integration.fonte.FontesDeDadosProperties;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Lista de alunos com a presença no CORE: sem leituras, ninguém aparece como ausente. Dados fictícios. */
class ListaDeAlunosPeloCoreTest {

    @Test
    void naoAfirmaASituacaoDeHoje() {
        JornadaService jornadas = mock(JornadaService.class);
        Base base = mock(Base.class);
        when(jornadas.hoje()).thenReturn(LocalDate.of(2026, 12, 15));
        when(jornadas.carregarBase()).thenReturn(base);
        CatalogoAlunosService catalogo = mock(CatalogoAlunosService.class);
        when(catalogo.doAno(any(), eq(2026))).thenReturn(List.of(new AlunoResumo(1, "Aluno Fictício", "AF", 30L, "Turma",
                "5º ano", "Matutino", 2026, "Escola Fictícia", 3L, null, null)));
        EscopoService escopo = mock(EscopoService.class);
        when(escopo.atual()).thenReturn(new Escopo(1L, Perfil.ADMIN, Set.of(), Set.of()));
        var service = new AlunosService(jornadas, catalogo, escopo, mock(DashboardProperties.class),
                new FontesDeDadosProperties(Fonte.CORE, Fonte.CORE, Fonte.CORE, Fonte.CORE, false));

        var lista = service.listar(FiltroAlunos.NENHUM, null, null, null);

        assertThat(lista.alunos().itens()).singleElement()
                .satisfies(a -> assertThat(a.estadoHoje()).isNull());
        verify(jornadas, never()).doDia(any(), any(), any());
    }
}

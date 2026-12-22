package br.com.ltgescolar.alunos.web;

import br.com.ltgescolar.alunos.application.AlunosService;
import br.com.ltgescolar.alunos.application.AlunosService.ListaDeAlunos;
import br.com.ltgescolar.alunos.application.FiltroAlunos;
import br.com.ltgescolar.alunos.application.FrequenciaDoAlunoService;
import br.com.ltgescolar.alunos.application.FrequenciaDoAlunoService.FrequenciaDoAluno;
import br.com.ltgescolar.alunos.application.PerfilAlunoService;
import br.com.ltgescolar.alunos.application.PerfilAlunoService.PerfilAluno;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Alunos: lista, busca por nome (POST), perfil auditado. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Alunos")
public class AlunosController {

    private final AlunosService alunos;
    private final PerfilAlunoService perfis;
    private final FrequenciaDoAlunoService frequencias;

    public AlunosController(AlunosService alunos, PerfilAlunoService perfis, FrequenciaDoAlunoService frequencias) {
        this.alunos = alunos;
        this.perfis = perfis;
        this.frequencias = frequencias;
    }

    @GetMapping("/alunos")
    @Operation(summary = "Alunos do ano letivo com a situação de hoje. Só filtros: a busca por nome é POST /alunos/busca.")
    ListaDeAlunos listar(FiltroAlunos filtro,
                         @RequestParam(required = false) Integer pagina,
                         @RequestParam(required = false) Integer tamanho) {
        return alunos.listar(filtro, null, pagina, tamanho);
    }

    @PostMapping("/alunos/busca")
    @Operation(summary = "Busca por nome (termo no corpo, sem acento e sem diferenciar maiúsculas).")
    ListaDeAlunos buscar(@Valid @RequestBody BuscaAlunosRequest pedido) {
        return alunos.listar(pedido.filtro(), pedido.termo(), pedido.pagina(), pedido.tamanho());
    }

    @GetMapping("/alunos/{id}/perfil")
    @Operation(summary = "Perfil do aluno (acesso auditado). Sem CPF nem endereço; foto só por link temporário.")
    PerfilAluno perfil(@PathVariable long id) {
        return perfis.perfil(id);
    }

    @GetMapping("/alunos/{id}/frequencia")
    @Operation(summary = "Frequência do aluno no período (até um ano), um item por dia com aula, como o CORE consolida.")
    FrequenciaDoAluno frequencia(@PathVariable long id,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return frequencias.doAluno(id, inicio, fim);
    }

    @GetMapping("/cadastro/opcoes-filtro")
    @Operation(summary = "Escolas, anos escolares e turmas do ano letivo, no escopo do usuário (para os filtros globais).")
    AlunosService.OpcoesDeFiltro opcoesDeFiltro(@RequestParam(required = false) Integer anoLetivo) {
        return alunos.opcoesDeFiltro(anoLetivo);
    }
}

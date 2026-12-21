package br.com.ltgescolar.alunos.web;

import br.com.ltgescolar.alunos.application.AlunosService;
import br.com.ltgescolar.alunos.application.AlunosService.ListaDeAlunos;
import br.com.ltgescolar.alunos.application.FiltroAlunos;
import br.com.ltgescolar.alunos.application.PerfilAlunoService;
import br.com.ltgescolar.alunos.application.PerfilAlunoService.PerfilAluno;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

    public AlunosController(AlunosService alunos, PerfilAlunoService perfis) {
        this.alunos = alunos;
        this.perfis = perfis;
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

    @GetMapping("/cadastro/opcoes-filtro")
    @Operation(summary = "Escolas, anos escolares e turmas do ano letivo, no escopo do usuário (para os filtros globais).")
    AlunosService.OpcoesDeFiltro opcoesDeFiltro(@RequestParam(required = false) Integer anoLetivo) {
        return alunos.opcoesDeFiltro(anoLetivo);
    }
}

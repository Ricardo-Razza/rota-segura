package br.com.rotasegura.sistema.web;

import br.com.rotasegura.sistema.application.SituacaoCoreService;
import br.com.rotasegura.sistema.application.RecursosDoPainel;
import br.com.rotasegura.sistema.application.SituacaoCoreService.SituacaoDoCore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sistema")
@Tag(name = "Sistema")
public class SistemaController {

    private final SituacaoCoreService situacaoCore;
    private final RecursosDoPainel recursos;

    public SistemaController(SituacaoCoreService situacaoCore, RecursosDoPainel recursos) {
        this.situacaoCore = situacaoCore;
        this.recursos = recursos;
    }

    @GetMapping("/recursos")
    @Operation(summary = "O que o painel consegue mostrar agora (presença disponível ou ainda não).")
    RecursosDoPainel.Recursos recursos() {
        return recursos.atuais();
    }

    @GetMapping("/core")
    @Operation(summary = "Situação da API v1 do CORE (sistema, versão, ambiente). 503 com o CORE fora do ar.")
    SituacaoDoCore core() {
        return situacaoCore.situacao();
    }
}

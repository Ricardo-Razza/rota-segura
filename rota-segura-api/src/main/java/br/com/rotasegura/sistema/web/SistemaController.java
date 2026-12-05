package br.com.rotasegura.sistema.web;

import br.com.rotasegura.sistema.application.SituacaoCoreService;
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

    public SistemaController(SituacaoCoreService situacaoCore) {
        this.situacaoCore = situacaoCore;
    }

    @GetMapping("/core")
    @Operation(summary = "Situação da API v1 do CORE (sistema, versão, ambiente). 503 com o CORE fora do ar.")
    SituacaoDoCore core() {
        return situacaoCore.situacao();
    }
}

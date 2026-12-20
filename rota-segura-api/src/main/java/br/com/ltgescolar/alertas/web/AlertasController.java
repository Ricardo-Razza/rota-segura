package br.com.ltgescolar.alertas.web;

import br.com.ltgescolar.alertas.application.AlertasService;
import br.com.ltgescolar.alertas.application.AlertasService.AlertaResposta;
import br.com.ltgescolar.alertas.application.AlertasService.ListaDeAlertas;
import br.com.ltgescolar.alertas.domain.StatusAlerta;
import br.com.ltgescolar.alertas.domain.TipoAlerta;
import br.com.ltgescolar.jornada.domain.Severidade;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Alertas da operação (persistidos no banco próprio; nada é escrito na API externa). */
@RestController
@RequestMapping("/api/v1/alertas")
@Tag(name = "Alertas")
public class AlertasController {

    private final AlertasService alertas;

    public AlertasController(AlertasService alertas) {
        this.alertas = alertas;
    }

    @GetMapping
    @Operation(summary = "Alertas no escopo, com o resumo de abertos por severidade (só ABERTO).")
    ListaDeAlertas listar(@RequestParam(required = false) StatusAlerta status,
                          @RequestParam(required = false) Severidade severidade,
                          @RequestParam(required = false) TipoAlerta tipo,
                          @RequestParam(required = false) Integer pagina,
                          @RequestParam(required = false) Integer tamanho) {
        return alertas.listar(status, severidade, tipo, pagina, tamanho);
    }

    @GetMapping("/resumo")
    @Operation(summary = "Só os contadores (badge do menu).")
    AlertasService.ResumoAlertas resumo() {
        return alertas.resumoAtual();
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Assumir (EM_ANALISE) ou resolver (RESOLVIDO, comentário obrigatório).")
    AlertaResposta alterar(@PathVariable long id, @Valid @RequestBody AlteracaoAlerta pedido) {
        return alertas.alterar(id, pedido.status(), pedido.comentario());
    }

    @PostMapping("/antigos/encerrar")
    @PreAuthorize("hasAnyRole('ADMIN','GESTAO','SECRETARIA')")
    @Operation(summary = "Encerra os alertas abertos de dias anteriores que já não ocorrem (409 se a quantidade mudou).")
    AlertasService.AlertasEncerrados encerrarAntigos(@Valid @RequestBody EncerramentoDeAntigos pedido) {
        return alertas.encerrarAntigos(pedido.quantidade());
    }

    /** @param quantidade total mostrado na tela e confirmado por quem pediu */
    public record EncerramentoDeAntigos(@Positive int quantidade) {
    }

    public record AlteracaoAlerta(@NotNull StatusAlerta status, @Size(max = 1000) String comentario) {

        @Override
        public String toString() {
            return "AlteracaoAlerta[status=" + status + "]";
        }
    }
}

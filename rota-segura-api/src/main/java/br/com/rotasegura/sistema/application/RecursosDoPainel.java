package br.com.rotasegura.sistema.application;

import br.com.rotasegura.shared.integration.fonte.FontesDeDadosProperties;
import org.springframework.stereotype.Service;

/** O que o painel consegue mostrar agora, para o front trocar o card por um aviso quando faltar a fonte. */
@Service
public class RecursosDoPainel {

    /** {@code presenca}: falso enquanto a presença (e com ela a jornada e a frequência) ainda não está disponível. */
    public record Recursos(boolean presenca) {
    }

    private final FontesDeDadosProperties fontes;

    public RecursosDoPainel(FontesDeDadosProperties fontes) {
        this.fontes = fontes;
    }

    public Recursos atuais() {
        return new Recursos(fontes.presencaDisponivel());
    }
}

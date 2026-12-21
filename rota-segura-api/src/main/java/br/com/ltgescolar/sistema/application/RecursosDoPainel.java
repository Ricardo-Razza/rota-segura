package br.com.ltgescolar.sistema.application;

import br.com.ltgescolar.presenca.integration.FonteDePresenca;
import org.springframework.stereotype.Service;

/** O que o painel consegue mostrar agora, para o front trocar o card por um aviso quando faltar a fonte. */
@Service
public class RecursosDoPainel {

    /** {@code presenca}: falso enquanto a presença (e com ela a jornada e a frequência) ainda não está disponível. */
    public record Recursos(boolean presenca) {
    }

    private final FonteDePresenca fontePresenca;

    public RecursosDoPainel(FonteDePresenca fontePresenca) {
        this.fontePresenca = fontePresenca;
    }

    public Recursos atuais() {
        return new Recursos(fontePresenca.disponivel());
    }
}

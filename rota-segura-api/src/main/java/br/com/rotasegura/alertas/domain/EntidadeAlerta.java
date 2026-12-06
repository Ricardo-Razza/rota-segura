package br.com.rotasegura.alertas.domain;

/** A que o alerta se refere (para o botão "ir para a entidade"). */
public enum EntidadeAlerta {
    ALUNO,
    VEICULO,
    LEITOR,
    /** Pendência de configuração do painel, sem entidade navegável. */
    CONFIGURACAO
}

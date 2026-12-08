package br.com.rotasegura.shared.web;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marca um GET de tela ao vivo cuja resposta montada pode ser reaproveitada por alguns segundos
 * (ver {@link br.com.rotasegura.shared.application.CacheDeRespostas}). A chave é o escopo do usuário mais
 * todos os parâmetros do método; nunca usar em escrita nem em resposta que dependa de outra coisa.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RespostaEmCache {

    /** Nome da tela, usado na métrica {@code rota.respostas.<nome>}. */
    String value();
}

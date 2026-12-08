package br.com.rotasegura.shared.web;

import br.com.rotasegura.auth.application.EscopoService;
import br.com.rotasegura.shared.application.CacheDeRespostas;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/** Aplica {@link RespostaEmCache}: chave = escopo do usuário autenticado + parâmetros do método. */
@Aspect
@Component
public class CacheDeRespostasAspecto {

    private final CacheDeRespostas cache;
    private final EscopoService escopo;

    public CacheDeRespostasAspecto(CacheDeRespostas cache, EscopoService escopo) {
        this.cache = cache;
        this.escopo = escopo;
    }

    @Around("@annotation(marca)")
    public Object aplicar(ProceedingJoinPoint chamada, RespostaEmCache marca) {
        List<Object> chave = new ArrayList<>();
        // O escopo traz o id do usuário: a resposta de um nunca é servida a outro.
        chave.add(escopo.atual());
        chave.addAll(Arrays.asList(chamada.getArgs()));
        return cache.obter(marca.value(), chave, () -> prosseguir(chamada));
    }

    private static Object prosseguir(ProceedingJoinPoint chamada) {
        try {
            return chamada.proceed();
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}

package br.com.rotasegura.shared.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

/**
 * ETag nos GET da API: se o cliente já tem a mesma resposta ({@code If-None-Match}), devolve 304 sem corpo.
 *
 * <p>Não é o {@code ShallowEtagHeaderFilter} do Spring porque ele desiste quando a resposta traz
 * {@code Cache-Control: no-store}, e o no-store fica: o painel roda em computador público e não pode gravar
 * dado de aluno no disco do navegador. O cliente guarda a última resposta só na memória da aba.
 *
 * <p>Fora: tempo real (SSE), exportações (arquivo em streaming), login e o repasse ao CORE.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class FiltroEtag extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String caminho = request.getRequestURI();
        return !"GET".equals(request.getMethod())
                || !caminho.startsWith("/api/v1/")
                || caminho.startsWith("/api/v1/stream")
                || caminho.startsWith("/api/v1/relatorios")
                || caminho.startsWith("/api/v1/auth")
                || caminho.startsWith("/api/v1/core");
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return true;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        ContentCachingResponseWrapper embrulho = new ContentCachingResponseWrapper(response);
        chain.doFilter(request, embrulho);
        if (request.isAsyncStarted()) {
            embrulho.copyBodyToResponse();
            return;
        }
        byte[] corpo = embrulho.getContentAsByteArray();
        if (embrulho.getStatus() == HttpServletResponse.SC_OK && corpo.length > 0) {
            String etag = "\"" + resumo(corpo) + "\"";
            if (etag.equals(request.getHeader(HttpHeaders.IF_NONE_MATCH))) {
                embrulho.resetBuffer();
                embrulho.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
                embrulho.setHeader(HttpHeaders.ETAG, etag);
                embrulho.setContentLength(0);
                embrulho.copyBodyToResponse();
                return;
            }
            embrulho.setHeader(HttpHeaders.ETAG, etag);
        }
        embrulho.copyBodyToResponse();
    }

    private static String resumo(byte[] corpo) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(corpo);
            return HexFormat.of().formatHex(hash, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

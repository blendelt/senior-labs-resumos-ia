package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.shared.error.LimiteRequisicoesException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Clock;
import java.time.Duration;

/** Aplica rate limit por IP nos endpoints de IA (protege custo e cota do Content Generator). */
@Component
public class IaRateLimitInterceptor implements HandlerInterceptor {

    private final LimitadorJanelaFixa limitador;

    public IaRateLimitInterceptor(@Value("${app.ia.rate-limit.requisicoes-por-minuto:10}") int porMinuto) {
        this.limitador = new LimitadorJanelaFixa(porMinuto, Duration.ofMinutes(1), Clock.systemUTC());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true; // preflight de CORS não consome cota
        }
        long aguardar = limitador.tentarConsumir(request.getRemoteAddr());
        if (aguardar > 0) {
            throw new LimiteRequisicoesException(aguardar);
        }
        return true;
    }
}

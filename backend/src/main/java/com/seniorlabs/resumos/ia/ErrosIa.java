package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.shared.error.IaIndisponivelException;
import com.seniorlabs.resumos.shared.error.IaTimeoutException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.Locale;

/** Traduz exceções HTTP do Spring para as exceções de domínio da integração com IA. */
final class ErrosIa {

    private ErrosIa() {
    }

    static RuntimeException traduzir(RestClientException e, String operacao) {
        if (e instanceof ResourceAccessException rae && ehTimeout(rae)) {
            return new IaTimeoutException("O Content Generator não respondeu a tempo (" + operacao + ").", e);
        }
        if (e instanceof RestClientResponseException resp) {
            return new IaIndisponivelException("O Content Generator retornou HTTP "
                    + resp.getStatusCode().value() + " (" + operacao + ").", e);
        }
        return new IaIndisponivelException("Não foi possível se comunicar com o Content Generator ("
                + operacao + ").", e);
    }

    /**
     * Falhas que costumam passar sozinhas: conexão derrubada pelo servidor, gateway indisponível
     * (502/503/504) e limite de requisições (429). Timeouts ficam de fora: repetir uma chamada que já
     * esperou o tempo máximo só dobraria a espera do usuário.
     */
    static boolean transitorio(RestClientException e) {
        if (e instanceof ResourceAccessException rae) {
            return !ehTimeout(rae);
        }
        if (e instanceof RestClientResponseException resp) {
            int status = resp.getStatusCode().value();
            return status == 429 || status == 502 || status == 503 || status == 504;
        }
        return false;
    }

    private static boolean ehTimeout(ResourceAccessException e) {
        Throwable causa = e;
        while (causa != null) {
            if (causa instanceof SocketTimeoutException || causa instanceof HttpTimeoutException) {
                return true;
            }
            String mensagem = causa.getMessage();
            if (mensagem != null && mensagem.toLowerCase(Locale.ROOT).contains("timed out")) {
                return true;
            }
            causa = causa.getCause();
        }
        return false;
    }
}

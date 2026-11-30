package com.seniorlabs.resumos.shared.error;

/** Violação de regra de negócio (ex.: nome duplicado). Mapeada para HTTP 409. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}

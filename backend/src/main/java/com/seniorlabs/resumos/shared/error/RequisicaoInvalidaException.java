package com.seniorlabs.resumos.shared.error;

/** Dado de entrada inválido que a validação dos DTOs não consegue pegar. Mapeada para HTTP 400. */
public class RequisicaoInvalidaException extends RuntimeException {

    public RequisicaoInvalidaException(String mensagem) {
        super(mensagem);
    }
}

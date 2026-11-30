package com.seniorlabs.resumos.shared.error;

/** O Content Generator não respondeu dentro do tempo limite. Mapeada para HTTP 504. */
public class IaTimeoutException extends RuntimeException {

    public IaTimeoutException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

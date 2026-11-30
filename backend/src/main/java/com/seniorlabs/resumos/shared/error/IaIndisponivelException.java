package com.seniorlabs.resumos.shared.error;

/** Falha ao se comunicar com o Content Generator. Mapeada para HTTP 502. */
public class IaIndisponivelException extends RuntimeException {

    public IaIndisponivelException(String mensagem) {
        super(mensagem);
    }

    public IaIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

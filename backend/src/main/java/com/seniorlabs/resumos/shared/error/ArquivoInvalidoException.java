package com.seniorlabs.resumos.shared.error;

/** Arquivo enviado não suportado, vazio ou ilegível. Mapeada para HTTP 422. */
public class ArquivoInvalidoException extends RuntimeException {

    public ArquivoInvalidoException(String mensagem) {
        super(mensagem);
    }

    public ArquivoInvalidoException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

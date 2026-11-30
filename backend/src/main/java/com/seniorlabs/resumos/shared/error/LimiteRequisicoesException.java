package com.seniorlabs.resumos.shared.error;

/** Rate limit do endpoint de IA atingido. Mapeada para HTTP 429. */
public class LimiteRequisicoesException extends RuntimeException {

    private final long segundosParaLiberar;

    public LimiteRequisicoesException(long segundosParaLiberar) {
        super("Limite de requisições ao assistente de IA atingido. Tente novamente em "
                + segundosParaLiberar + " segundo(s).");
        this.segundosParaLiberar = segundosParaLiberar;
    }

    public long getSegundosParaLiberar() {
        return segundosParaLiberar;
    }
}

package com.seniorlabs.resumos.resumo;

/** Como o resumo foi produzido. */
public enum OrigemResumo {
    /** Escrito pelo usuário. */
    MANUAL,
    /** Gerado pela IA a partir de um texto (arquivo enviado ou colado). */
    IA_TEXTO,
    /** Gerado pela IA a partir de um tema. */
    IA_TEMA
}

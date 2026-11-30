package com.seniorlabs.resumos.extracao;

/**
 * Resultado da extração, exibido como pré-visualização antes de resumir.
 *
 * @param truncado true quando o texto passou do limite configurado e foi cortado
 */
public record ExtracaoResponse(
        String nomeArquivo,
        String tipo,
        String texto,
        int caracteres,
        int palavras,
        boolean truncado) {
}

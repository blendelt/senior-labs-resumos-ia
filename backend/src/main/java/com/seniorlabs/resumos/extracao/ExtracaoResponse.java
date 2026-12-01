package com.seniorlabs.resumos.extracao;

public record ExtracaoResponse(
        String nomeArquivo,
        String tipo,
        String texto,
        int caracteres,
        int palavras,
        boolean truncado) {
}

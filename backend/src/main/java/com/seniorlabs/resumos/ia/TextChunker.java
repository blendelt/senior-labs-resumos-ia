package com.seniorlabs.resumos.ia;

import java.util.ArrayList;
import java.util.List;

/**
 * Divide textos longos em blocos que cabem no contexto do modelo, cortando preferencialmente
 * entre parágrafos, depois entre frases e, por último, entre palavras.
 */
public final class TextChunker {

    private static final String[] SEPARADORES = {"\n\n", "\n", ". ", "? ", "! ", "; ", " "};

    private TextChunker() {
    }

    public static List<String> dividir(String texto, int maxCaracteres) {
        if (maxCaracteres <= 0) {
            throw new IllegalArgumentException("maxCaracteres deve ser positivo");
        }
        if (texto == null || texto.isBlank()) {
            return List.of();
        }
        String limpo = texto.strip();
        if (limpo.length() <= maxCaracteres) {
            return List.of(limpo);
        }

        List<String> blocos = new ArrayList<>();
        int inicio = 0;
        while (inicio < limpo.length()) {
            int fim = Math.min(inicio + maxCaracteres, limpo.length());
            if (fim < limpo.length()) {
                fim = melhorCorte(limpo, inicio, fim);
            }
            String bloco = limpo.substring(inicio, fim).strip();
            if (!bloco.isEmpty()) {
                blocos.add(bloco);
            }
            inicio = fim;
        }
        return blocos;
    }

    /**
     * Devolve o final do texto com no máximo {@code maxCaracteres}, começando de preferência no início de
     * uma frase (ou, se não houver, de uma palavra). Usado para dar continuidade entre blocos consecutivos
     * sem duplicar conteúdo nos blocos em si.
     */
    public static String finalDe(String texto, int maxCaracteres) {
        if (texto == null || texto.isBlank() || maxCaracteres <= 0) {
            return "";
        }
        String limpo = texto.strip();
        if (limpo.length() <= maxCaracteres) {
            return limpo;
        }
        int inicio = limpo.length() - maxCaracteres;
        int limiteFrase = inicio + maxCaracteres / 2; // não aceita um final curto demais
        for (String separador : new String[]{"\n", ". ", "? ", "! "}) {
            int pos = limpo.indexOf(separador, inicio);
            if (pos >= 0 && pos < limiteFrase) {
                return limpo.substring(pos + separador.length()).strip();
            }
        }
        int espaco = limpo.indexOf(' ', inicio);
        return (espaco >= 0 ? limpo.substring(espaco + 1) : limpo.substring(inicio)).strip();
    }

    /** Procura o separador mais "natural" na segunda metade da janela [inicio, fim). */
    private static int melhorCorte(String texto, int inicio, int fim) {
        int minimo = inicio + (fim - inicio) / 2;
        for (String separador : SEPARADORES) {
            int pos = texto.lastIndexOf(separador, fim - separador.length());
            if (pos >= minimo) {
                return pos + separador.length();
            }
        }
        return fim; // palavra gigante sem espaços: corta no limite
    }
}

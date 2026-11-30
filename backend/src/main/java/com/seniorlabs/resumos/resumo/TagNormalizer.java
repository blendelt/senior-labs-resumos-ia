package com.seniorlabs.resumos.resumo;

import java.text.Collator;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Padroniza as tags (palavras-chave) do resumo: minúsculas, sem espaços extras e sem '#',
 * sem duplicadas, com limite de quantidade e tamanho. Assim "Funções", " funções " e "#Funções"
 * viram a mesma tag e o filtro por tag funciona de forma previsível.
 */
public final class TagNormalizer {

    public static final int MAX_TAGS = 15;
    public static final int MAX_TAMANHO_TAG = 40;

    private static final Locale PT_BR = Locale.of("pt", "BR");

    private TagNormalizer() {
    }

    /**
     * Ordena em ordem alfabética do português ("álgebra" antes de "frança"), de forma independente
     * da collation configurada no banco.
     */
    public static List<String> ordenar(Collection<String> tags) {
        Collator collator = Collator.getInstance(PT_BR); // Collator não é thread-safe: uma instância por chamada
        Comparator<String> comparador = collator::compare;
        return tags.stream().sorted(comparador).toList();
    }

    public static Set<String> normalizar(Collection<String> tags) {
        Set<String> resultado = new LinkedHashSet<>();
        if (tags == null) {
            return resultado;
        }
        for (String tag : tags) {
            String limpa = normalizar(tag);
            if (!limpa.isEmpty()) {
                resultado.add(limpa);
            }
            if (resultado.size() == MAX_TAGS) {
                break;
            }
        }
        return resultado;
    }

    public static String normalizar(String tag) {
        if (tag == null) {
            return "";
        }
        String limpa = tag.strip()
                .replaceFirst("^#+", "")
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT)
                .strip();
        return limpa.length() > MAX_TAMANHO_TAG ? limpa.substring(0, MAX_TAMANHO_TAG).strip() : limpa;
    }
}

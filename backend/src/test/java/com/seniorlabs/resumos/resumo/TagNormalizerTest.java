package com.seniorlabs.resumos.resumo;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class TagNormalizerTest {

    @Test
    void padronizaMinusculasEspacosEHashtagESemDuplicadas() {
        assertThat(TagNormalizer.normalizar(List.of(" Funções ", "#funções", "Função   Afim", "", "  ")))
                .containsExactly("funções", "função afim");
    }

    @Test
    void ignoraNulos() {
        assertThat(TagNormalizer.normalizar((List<String>) null)).isEmpty();
        assertThat(TagNormalizer.normalizar(new ArrayList<>(Arrays.asList("a", null, "b")))).containsExactly("a", "b");
    }

    @Test
    void limitaQuantidadeETamanho() {
        List<String> muitas = IntStream.range(0, 30).mapToObj(i -> "tag" + i).toList();

        assertThat(TagNormalizer.normalizar(muitas)).hasSize(TagNormalizer.MAX_TAGS);
        assertThat(TagNormalizer.normalizar("x".repeat(100))).hasSize(TagNormalizer.MAX_TAMANHO_TAG);
    }
}

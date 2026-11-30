package com.seniorlabs.resumos.ia;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextChunkerTest {

    @Test
    void textoCurtoViraUmUnicoBloco() {
        assertThat(TextChunker.dividir("  Uma frase curta.  ", 100)).containsExactly("Uma frase curta.");
    }

    @Test
    void textoVazioNaoGeraBlocos() {
        assertThat(TextChunker.dividir("   ", 100)).isEmpty();
        assertThat(TextChunker.dividir(null, 100)).isEmpty();
    }

    @Test
    void cortaPreferencialmenteEntreParagrafos() {
        String p1 = "a".repeat(60);
        String p2 = "b".repeat(60);
        List<String> blocos = TextChunker.dividir(p1 + "\n\n" + p2, 100);

        assertThat(blocos).containsExactly(p1, p2);
    }

    @Test
    void cortaEntreFrasesQuandoNaoHaParagrafo() {
        String texto = "Primeira frase bem longa aqui. Segunda frase também longa. Terceira frase final.";
        List<String> blocos = TextChunker.dividir(texto, 40);

        assertThat(blocos).allSatisfy(b -> assertThat(b.length()).isLessThanOrEqualTo(40));
        assertThat(blocos.getFirst()).isEqualTo("Primeira frase bem longa aqui.");
    }

    @Test
    void nenhumBlocoPassaDoLimiteENenhumConteudoSePerde() {
        String texto = "palavra ".repeat(5_000);
        List<String> blocos = TextChunker.dividir(texto, 1_000);

        assertThat(blocos).allSatisfy(b -> assertThat(b.length()).isLessThanOrEqualTo(1_000));
        assertThat(String.join(" ", blocos).split(" ")).hasSize(5_000);
    }

    @Test
    void palavraSemEspacosMaiorQueOLimiteEhCortadaNoLimite() {
        List<String> blocos = TextChunker.dividir("x".repeat(250), 100);

        assertThat(blocos).extracting(String::length).containsExactly(100, 100, 50);
    }

    @Test
    void finalDeComecaNoInicioDeUmaFrase() {
        String texto = "Frase inicial bem comprida que não deve aparecer. Segunda frase. Terceira frase final.";

        assertThat(TextChunker.finalDe(texto, 40)).isEqualTo("Segunda frase. Terceira frase final.");
    }

    @Test
    void finalDeSemFrasesComecaNumaPalavraInteira() {
        String fim = TextChunker.finalDe("palavra ".repeat(20), 30);

        assertThat(fim.length()).isLessThanOrEqualTo(30);
        assertThat(fim).startsWith("palavra").endsWith("palavra");
    }

    @Test
    void finalDeTextoCurtoOuVazio() {
        assertThat(TextChunker.finalDe("  curto  ", 100)).isEqualTo("curto");
        assertThat(TextChunker.finalDe(null, 100)).isEmpty();
    }

    @Test
    void limiteInvalidoLancaExcecao() {
        assertThatThrownBy(() -> TextChunker.dividir("abc", 0)).isInstanceOf(IllegalArgumentException.class);
    }
}

package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.ia.RespostaResumoParser.ResumoGerado;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RespostaResumoParserTest {

    @Test
    void separaConteudoETagsDaUltimaLinha() {
        ResumoGerado r = RespostaResumoParser.ler("""
                Funções relacionam conjuntos.

                - Domínio: valores de entrada.

                TAGS: Funções, domínio, Imagem
                """);

        assertThat(r.conteudo()).isEqualTo("Funções relacionam conjuntos.\n\n- Domínio: valores de entrada.");
        assertThat(r.tags()).containsExactly("funções", "domínio", "imagem");
    }

    @Test
    void usaAsTagsDaPrimeiraLinhaMesmoQueOConteudoTenhaOutraLinhaParecida() {
        ResumoGerado r = RespostaResumoParser.ler("""
                TAGS: ecologia, biomas
                ## Visão geral
                Texto do resumo.
                Palavras-chave: termo citado no próprio material
                """);

        assertThat(r.tags()).containsExactly("ecologia", "biomas");
        assertThat(r.conteudo()).startsWith("## Visão geral").contains("Palavras-chave: termo citado");
    }

    @Test
    void aceitaVariacoesDeFormatacaoDoModelo() {
        ResumoGerado r = RespostaResumoParser.ler("Resumo.\n**Palavras-chave:** álgebra; *equações*, #reta.");

        assertThat(r.conteudo()).isEqualTo("Resumo.");
        assertThat(r.tags()).containsExactly("álgebra", "equações", "reta");
    }

    @Test
    void semLinhaDeTagsMantemTodoOConteudo() {
        ResumoGerado r = RespostaResumoParser.ler("  Apenas o resumo.  ");

        assertThat(r.conteudo()).isEqualTo("Apenas o resumo.");
        assertThat(r.tags()).isEmpty();
    }

    @Test
    void respostaVaziaNaoQuebra() {
        assertThat(RespostaResumoParser.ler(null).conteudo()).isEmpty();
    }
}

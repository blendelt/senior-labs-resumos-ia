package com.seniorlabs.resumos.ia;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PromptFactoryTest {

    @Test
    void tamanhoAlvoEhProporcionalAoMaterialELimitado() {
        assertThat(PromptFactory.palavrasAlvo(300)).isEqualTo(PromptFactory.PALAVRAS_MINIMAS);
        assertThat(PromptFactory.palavrasAlvo(4_000)).isEqualTo(500);
        assertThat(PromptFactory.palavrasAlvo(200_000)).isEqualTo(PromptFactory.PALAVRAS_MAXIMAS);
    }

    @Test
    void resumoPedeSecoesNaOrdemDoMaterialETamanhoAlvo() {
        String prompt = PromptFactory.resumirTexto("Conteúdo da aula.", "Disciplina: Física | Aula: Óptica", 4_000);

        assertThat(prompt)
                .contains("## Visão geral")
                .contains("NA MESMA ORDEM")
                .contains("NO MÁXIMO 3 seções").contains("no máximo 600 palavras")
                .contains("Disciplina: Física")
                .contains("TAGS:")
                .contains("<<<INICIO>>>\nConteúdo da aula.\n<<<FIM>>>");
    }

    @Test
    void trechoSemFinalAnteriorNaoMencionaContinuidade() {
        String prompt = PromptFactory.resumirTrecho("Texto.", 1, 3, null, "", 3_000);

        assertThat(prompt).contains("é a parte 1 de 3").doesNotContain("terminava assim");
    }
}

package com.seniorlabs.resumos.extracao;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TextoNormalizerTest {

    @Test
    void desfazHifenizacaoNaQuebraDeLinha() {
        assertThat(TextoNormalizer.normalizar("o conheci-\nmento científico")).isEqualTo("o conhecimento científico");
    }

    @Test
    void juntaLinhasQuebradasNoMeioDaFrase() {
        String pdf = "A fotossíntese é o processo pelo qual\nas plantas convertem luz,\nágua e gás carbônico.\nOcorre nos cloroplastos.";

        assertThat(TextoNormalizer.normalizar(pdf)).isEqualTo(
                "A fotossíntese é o processo pelo qual as plantas convertem luz, água e gás carbônico.\n"
                        + "Ocorre nos cloroplastos.");
    }

    @Test
    void preservaTitulosEListas() {
        String texto = "Introdução\n\nConceitos:\n- primeiro item\n- segundo item\n1. passo um";

        assertThat(TextoNormalizer.normalizar(texto)).isEqualTo(texto);
    }

    @Test
    void removeNumeracaoDePaginaECabecalhosRepetidosDoPdf() {
        String[] conteudos = {"A célula é a unidade básica da vida.", "A membrana controla o que entra e sai.",
                "O núcleo guarda o material genético.", "As mitocôndrias produzem energia.",
                "Os ribossomos sintetizam proteínas.", "O citoplasma abriga as organelas."};
        StringBuilder pdf = new StringBuilder();
        for (int pagina = 1; pagina <= conteudos.length; pagina++) {
            pdf.append("Curso de Biologia - Prof. Silva\n")
                    .append(conteudos[pagina - 1]).append('\n')
                    .append("- ").append(pagina).append(" -\n")
                    .append("Página ").append(pagina).append(" de 6\n\n");
        }

        String limpo = TextoNormalizer.removerRuidoDePdf(pdf.toString(), 6);

        assertThat(limpo).isEqualTo(String.join("\n\n", conteudos));
    }

    @Test
    void preservaNumerosDeTabelaEConteudoDePdfCurto() {
        String tabela = "Ano\nPopulação\n1990\n150\n2000\n170\n2010\n190\n2020\n210";
        String limpo = TextoNormalizer.removerRuidoDePdf(tabela, 2);

        assertThat(limpo).isEqualTo(tabela);
    }
}

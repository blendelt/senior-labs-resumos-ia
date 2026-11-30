package com.seniorlabs.resumos.extracao;

import com.seniorlabs.resumos.shared.error.ArquivoInvalidoException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextExtractionServiceTest {

    private final TextExtractionService service = new TextExtractionService(600_000);

    @Test
    void extraiTextoDePdf() throws IOException {
        ExtracaoResponse r = extrair("aula-funcoes.pdf");

        assertThat(r.tipo()).isEqualTo("PDF");
        assertThat(r.texto()).contains("Aula 03 - Funcoes").contains("f(x) = ax + b");
        assertThat(r.truncado()).isFalse();
    }

    @Test
    void extraiTextoDeDocxPreservandoAcentos() throws IOException {
        ExtracaoResponse r = extrair("revolucao-francesa.docx");

        assertThat(r.tipo()).isEqualTo("DOCX");
        assertThat(r.texto()).contains("Revolução Francesa").contains("queda da Bastilha");
    }

    @Test
    void extraiENormalizaTextoDeTxt() throws IOException {
        ExtracaoResponse r = extrair("fotossintese.txt");

        assertThat(r.tipo()).isEqualTo("TXT");
        assertThat(r.texto()).isEqualTo(
                "Fotossíntese\n\nProcesso pelo qual plantas convertem luz em energia química.\nOcorre nos cloroplastos.");
        assertThat(r.palavras()).isEqualTo(13);
        assertThat(r.caracteres()).isEqualTo(r.texto().length());
    }

    @Test
    void rejeitaFormatoNaoSuportado() {
        assertThatThrownBy(() -> extrair("imagem.png"))
                .isInstanceOf(ArquivoInvalidoException.class)
                .hasMessageContaining("PDF, DOCX ou TXT");
    }

    @Test
    void rejeitaArquivoSemTexto() {
        InputStream vazio = new ByteArrayInputStream("   \n  ".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.extrair("vazio.txt", vazio))
                .isInstanceOf(ArquivoInvalidoException.class)
                .hasMessageContaining("Não foi possível extrair texto");
    }

    @Test
    void truncaTextoAcimaDoLimite() {
        TextExtractionService limitado = new TextExtractionService(10);
        InputStream in = new ByteArrayInputStream("abcdefghij klmnopqrstuvwxyz".getBytes(StandardCharsets.UTF_8));

        ExtracaoResponse r = limitado.extrair("longo.txt", in);

        assertThat(r.truncado()).isTrue();
        assertThat(r.texto()).isEqualTo("abcdefghij");
    }

    private ExtracaoResponse extrair(String arquivo) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/arquivos/" + arquivo)) {
            assertThat(in).as("arquivo de teste %s", arquivo).isNotNull();
            return service.extrair(arquivo, in);
        }
    }
}

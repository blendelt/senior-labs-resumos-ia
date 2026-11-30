package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.resumo.OrigemResumo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class IaDtos {

    private IaDtos() {
    }

    public record ResumirTextoRequest(
            @NotBlank(message = "Informe o texto a ser resumido")
            @Size(max = 600_000, message = "O texto deve ter no máximo 600.000 caracteres")
            String texto,

            /* Opcional: dá contexto (disciplina/aula) ao prompt. */
            Long aulaId) {
    }

    public record GerarPorTemaRequest(
            @NotBlank(message = "Informe o tema")
            @Size(min = 3, max = 300, message = "O tema deve ter entre 3 e 300 caracteres")
            String tema,

            Long aulaId) {
    }

    /**
     * Resumo gerado pela IA. Não é salvo automaticamente: o usuário revisa/edita e salva pelo
     * endpoint de resumos da aula, informando a origem retornada aqui.
     */
    public record ResumoGeradoResponse(
            String conteudo,
            List<String> tagsSugeridas,
            OrigemResumo origem,
            int blocosProcessados,
            int chamadasIa,
            int promptTokens,
            int replyTokens,
            boolean textoTruncado,
            long duracaoMs) {
    }
}

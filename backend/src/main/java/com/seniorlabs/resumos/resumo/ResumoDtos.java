package com.seniorlabs.resumos.resumo;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

public final class ResumoDtos {

    private ResumoDtos() {
    }

    public record ResumoRequest(
            @NotBlank(message = "O título é obrigatório")
            @Size(max = 200, message = "O título deve ter no máximo 200 caracteres")
            String titulo,

            @NotBlank(message = "O conteúdo é obrigatório")
            @Size(max = 200_000, message = "O conteúdo deve ter no máximo 200.000 caracteres")
            String conteudo,

            @Size(max = 30, message = "Informe no máximo 30 tags")
            List<String> tags,

            /* Opcional: quando ausente, o resumo é considerado MANUAL. */
            OrigemResumo origem) {
    }

    public record ResumoResponse(
            Long id,
            Long aulaId,
            String aulaTitulo,
            Long disciplinaId,
            String disciplinaNome,
            String titulo,
            String conteudo,
            List<String> tags,
            OrigemResumo origem,
            int tamanho,
            Instant criadoEm,
            Instant atualizadoEm) {

        static ResumoResponse de(Resumo r) {
            var aula = r.getAula();
            return new ResumoResponse(r.getId(), aula.getId(), aula.getTitulo(),
                    aula.getDisciplina().getId(), aula.getDisciplina().getNome(),
                    r.getTitulo(), r.getConteudo(), TagNormalizer.ordenar(r.getTags()),
                    r.getOrigem(), r.getConteudo().length(), r.getCriadoEm(), r.getAtualizadoEm());
        }
    }

    public enum Ordenacao {
        RELEVANCIA, DATA, TAMANHO
    }

    public enum Direcao {
        ASC, DESC
    }

    public record FiltroBusca(
            String texto,
            Long disciplinaId,
            Long aulaId,
            List<String> tags,
            Ordenacao ordenacao,
            Direcao direcao,
            int pagina,
            int tamanhoPagina) {

        /** Página a partir de 0, tamanho entre 1 e o máximo e tags no mesmo formato da gravação. */
        FiltroBusca normalizado(int tamanhoMaximo) {
            List<String> tagsNormalizadas = tags == null ? List.of() : List.copyOf(TagNormalizer.normalizar(tags));
            return new FiltroBusca(texto, disciplinaId, aulaId, tagsNormalizadas, ordenacao, direcao,
                    Math.max(pagina, 0), Math.clamp(tamanhoPagina, 1, tamanhoMaximo));
        }
    }

    public record ResumoItemBusca(
            Long id,
            String titulo,
            String trecho,
            List<String> tags,
            OrigemResumo origem,
            int tamanho,
            Long aulaId,
            String aulaTitulo,
            Long disciplinaId,
            String disciplinaNome,
            Instant atualizadoEm,
            double relevancia) {
    }

    public record PaginaBusca(List<ResumoItemBusca> itens, long total, int pagina, int tamanhoPagina) {
    }
}

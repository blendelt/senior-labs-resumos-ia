package com.seniorlabs.resumos.disciplina;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class DisciplinaDtos {

    private DisciplinaDtos() {
    }

    public record DisciplinaRequest(
            @NotBlank(message = "O nome é obrigatório")
            @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres")
            String nome,

            @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres")
            String descricao) {
    }

    public record DisciplinaResponse(Long id, String nome, String descricao, Instant criadoEm) {

        static DisciplinaResponse de(Disciplina d) {
            return new DisciplinaResponse(d.getId(), d.getNome(), d.getDescricao(), d.getCriadoEm());
        }
    }
}

package com.seniorlabs.resumos.aula;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;

public final class AulaDtos {

    private AulaDtos() {
    }

    public record AulaRequest(
            @NotBlank(message = "O título é obrigatório")
            @Size(max = 160, message = "O título deve ter no máximo 160 caracteres")
            String titulo,

            @PositiveOrZero(message = "O número da aula não pode ser negativo")
            Integer numero,

            LocalDate dataAula) {
    }

    public record AulaResponse(
            Long id,
            Long disciplinaId,
            String disciplinaNome,
            String titulo,
            Integer numero,
            LocalDate dataAula,
            boolean possuiResumo,
            Instant criadoEm) {

        static AulaResponse de(Aula a, boolean possuiResumo) {
            return new AulaResponse(a.getId(), a.getDisciplina().getId(), a.getDisciplina().getNome(),
                    a.getTitulo(), a.getNumero(), a.getDataAula(), possuiResumo, a.getCriadoEm());
        }
    }
}

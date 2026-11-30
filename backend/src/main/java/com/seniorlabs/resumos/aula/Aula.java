package com.seniorlabs.resumos.aula;

import com.seniorlabs.resumos.disciplina.Disciplina;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "aula")
public class Aula {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "disciplina_id", nullable = false)
    private Disciplina disciplina;

    @Column(nullable = false, length = 160)
    private String titulo;

    private Integer numero;

    @Column(name = "data_aula")
    private LocalDate dataAula;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    protected Aula() {
        // JPA
    }

    public Aula(Disciplina disciplina, String titulo, Integer numero, LocalDate dataAula) {
        this.disciplina = disciplina;
        this.titulo = titulo;
        this.numero = numero;
        this.dataAula = dataAula;
    }

    @PrePersist
    void aoCriar() {
        if (criadoEm == null) {
            criadoEm = Instant.now();
        }
    }

    public void atualizar(String titulo, Integer numero, LocalDate dataAula) {
        this.titulo = titulo;
        this.numero = numero;
        this.dataAula = dataAula;
    }

    public Long getId() {
        return id;
    }

    public Disciplina getDisciplina() {
        return disciplina;
    }

    public String getTitulo() {
        return titulo;
    }

    public Integer getNumero() {
        return numero;
    }

    public LocalDate getDataAula() {
        return dataAula;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}

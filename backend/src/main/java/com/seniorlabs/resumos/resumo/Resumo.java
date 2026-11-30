package com.seniorlabs.resumos.resumo;

import com.seniorlabs.resumos.aula.Aula;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Resumo de uma aula. A coluna {@code busca} (tsvector) existe na tabela, mas é gerada pelo
 * PostgreSQL e por isso não é mapeada aqui: a busca é feita em {@link ResumoBuscaRepository}.
 */
@Entity
@Table(name = "resumo")
public class Resumo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "aula_id", nullable = false, unique = true)
    private Aula aula;

    @Column(nullable = false, length = 200)
    private String titulo;

    @Column(nullable = false, columnDefinition = "text")
    private String conteudo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrigemResumo origem;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "resumo_tag", joinColumns = @JoinColumn(name = "resumo_id"))
    @Column(name = "tag", nullable = false, length = TagNormalizer.MAX_TAMANHO_TAG)
    private Set<String> tags = new LinkedHashSet<>();

    @Column(name = "criado_em", nullable = false, updatable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected Resumo() {
        // JPA
    }

    public Resumo(Aula aula, String titulo, String conteudo, OrigemResumo origem, Set<String> tags) {
        this.aula = aula;
        aplicar(titulo, conteudo, origem, tags);
    }

    @PrePersist
    void aoCriar() {
        Instant agora = Instant.now();
        if (criadoEm == null) {
            criadoEm = agora;
        }
        if (atualizadoEm == null) {
            atualizadoEm = agora;
        }
    }

    public void atualizar(String titulo, String conteudo, OrigemResumo origem, Set<String> novasTags) {
        aplicar(titulo, conteudo, origem, novasTags);
    }

    private void aplicar(String titulo, String conteudo, OrigemResumo origem, Set<String> novasTags) {
        this.titulo = titulo;
        this.conteudo = conteudo;
        this.origem = origem;
        this.tags.clear();
        this.tags.addAll(novasTags);
        // setado explicitamente: mudar só as tags não dispara @PreUpdate na entidade
        this.atualizadoEm = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Aula getAula() {
        return aula;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getConteudo() {
        return conteudo;
    }

    public OrigemResumo getOrigem() {
        return origem;
    }

    public Set<String> getTags() {
        return Set.copyOf(tags);
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}

package com.seniorlabs.resumos.aula;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AulaRepository extends JpaRepository<Aula, Long> {

    @Query("""
            select a from Aula a
            join fetch a.disciplina
            where a.disciplina.id = :disciplinaId
            order by a.numero asc nulls last, a.criadoEm asc
            """)
    List<Aula> listarPorDisciplina(@Param("disciplinaId") Long disciplinaId);

    @EntityGraph(attributePaths = "disciplina")
    Optional<Aula> findWithDisciplinaById(Long id);

    /** Dentre as aulas informadas, retorna os ids das que já possuem resumo (uma única query). */
    @Query(value = "select r.aula_id from resumo r where r.aula_id in (:aulaIds)", nativeQuery = true)
    List<Long> idsComResumo(@Param("aulaIds") List<Long> aulaIds);
}

package com.seniorlabs.resumos.resumo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ResumoRepository extends JpaRepository<Resumo, Long> {

    Optional<Resumo> findByAulaId(Long aulaId);

    @Query(value = "select distinct t.tag from resumo_tag t", nativeQuery = true)
    List<String> listarTags();
}

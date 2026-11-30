package com.seniorlabs.resumos.aula;

import com.seniorlabs.resumos.aula.AulaDtos.AulaRequest;
import com.seniorlabs.resumos.aula.AulaDtos.AulaResponse;
import com.seniorlabs.resumos.disciplina.Disciplina;
import com.seniorlabs.resumos.disciplina.DisciplinaService;
import com.seniorlabs.resumos.shared.error.RecursoNaoEncontradoException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class AulaService {

    private final AulaRepository repository;
    private final DisciplinaService disciplinaService;

    public AulaService(AulaRepository repository, DisciplinaService disciplinaService) {
        this.repository = repository;
        this.disciplinaService = disciplinaService;
    }

    public List<AulaResponse> listarPorDisciplina(Long disciplinaId) {
        disciplinaService.obter(disciplinaId); // 404 se a disciplina não existir
        List<Aula> aulas = repository.listarPorDisciplina(disciplinaId);
        if (aulas.isEmpty()) {
            return List.of();
        }
        Set<Long> comResumo = new HashSet<>(repository.idsComResumo(aulas.stream().map(Aula::getId).toList()));
        return aulas.stream().map(a -> AulaResponse.de(a, comResumo.contains(a.getId()))).toList();
    }

    public AulaResponse buscar(Long id) {
        Aula aula = obter(id);
        return AulaResponse.de(aula, possuiResumo(id));
    }

    @Transactional
    public AulaResponse criar(Long disciplinaId, AulaRequest request) {
        Disciplina disciplina = disciplinaService.obter(disciplinaId);
        Aula aula = repository.save(new Aula(disciplina, request.titulo().trim(), request.numero(), request.dataAula()));
        return AulaResponse.de(aula, false);
    }

    @Transactional
    public AulaResponse atualizar(Long id, AulaRequest request) {
        Aula aula = obter(id);
        aula.atualizar(request.titulo().trim(), request.numero(), request.dataAula());
        return AulaResponse.de(aula, possuiResumo(id));
    }

    /** Remove a aula; o resumo vinculado é removido em cascata pelo banco. */
    @Transactional
    public void excluir(Long id) {
        repository.delete(obter(id));
    }

    /** Usado pela feature de resumos para garantir que a aula existe. */
    public Aula obter(Long id) {
        return repository.findWithDisciplinaById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aula", id));
    }

    private boolean possuiResumo(Long aulaId) {
        return !repository.idsComResumo(List.of(aulaId)).isEmpty();
    }
}

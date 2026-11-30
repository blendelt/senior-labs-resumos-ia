package com.seniorlabs.resumos.disciplina;

import com.seniorlabs.resumos.disciplina.DisciplinaDtos.DisciplinaRequest;
import com.seniorlabs.resumos.disciplina.DisciplinaDtos.DisciplinaResponse;
import com.seniorlabs.resumos.shared.error.RecursoNaoEncontradoException;
import com.seniorlabs.resumos.shared.error.RegraNegocioException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class DisciplinaService {

    private final DisciplinaRepository repository;

    public DisciplinaService(DisciplinaRepository repository) {
        this.repository = repository;
    }

    public List<DisciplinaResponse> listar() {
        return repository.findAllByOrderByNomeAsc().stream().map(DisciplinaResponse::de).toList();
    }

    public DisciplinaResponse buscar(Long id) {
        return DisciplinaResponse.de(obter(id));
    }

    @Transactional
    public DisciplinaResponse criar(DisciplinaRequest request) {
        String nome = request.nome().trim();
        if (repository.existsByNomeIgnoreCase(nome)) {
            throw new RegraNegocioException("Já existe uma disciplina com o nome '" + nome + "'.");
        }
        Disciplina salva = repository.save(new Disciplina(nome, normalizar(request.descricao())));
        return DisciplinaResponse.de(salva);
    }

    @Transactional
    public DisciplinaResponse atualizar(Long id, DisciplinaRequest request) {
        Disciplina disciplina = obter(id);
        String nome = request.nome().trim();
        if (repository.existsByNomeIgnoreCaseAndIdNot(nome, id)) {
            throw new RegraNegocioException("Já existe uma disciplina com o nome '" + nome + "'.");
        }
        disciplina.atualizar(nome, normalizar(request.descricao()));
        return DisciplinaResponse.de(disciplina);
    }

    /** Remove a disciplina; aulas e resumos vinculados são removidos em cascata pelo banco. */
    @Transactional
    public void excluir(Long id) {
        repository.delete(obter(id));
    }

    /** Usado por outras features que precisam garantir que a disciplina existe. */
    public Disciplina obter(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Disciplina", id));
    }

    private static String normalizar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}

package com.seniorlabs.resumos.aula;

import com.seniorlabs.resumos.aula.AulaDtos.AulaRequest;
import com.seniorlabs.resumos.aula.AulaDtos.AulaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Aulas")
public class AulaController {

    private final AulaService service;

    public AulaController(AulaService service) {
        this.service = service;
    }

    @GetMapping("/disciplinas/{disciplinaId}/aulas")
    @Operation(summary = "Lista as aulas de uma disciplina")
    public List<AulaResponse> listar(@PathVariable Long disciplinaId) {
        return service.listarPorDisciplina(disciplinaId);
    }

    @PostMapping("/disciplinas/{disciplinaId}/aulas")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cria uma aula na disciplina")
    public AulaResponse criar(@PathVariable Long disciplinaId, @Valid @RequestBody AulaRequest request) {
        return service.criar(disciplinaId, request);
    }

    @GetMapping("/aulas/{id}")
    @Operation(summary = "Busca uma aula")
    public AulaResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    @PutMapping("/aulas/{id}")
    @Operation(summary = "Atualiza uma aula")
    public AulaResponse atualizar(@PathVariable Long id, @Valid @RequestBody AulaRequest request) {
        return service.atualizar(id, request);
    }

    @DeleteMapping("/aulas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Exclui uma aula (e seu resumo)")
    public void excluir(@PathVariable Long id) {
        service.excluir(id);
    }
}

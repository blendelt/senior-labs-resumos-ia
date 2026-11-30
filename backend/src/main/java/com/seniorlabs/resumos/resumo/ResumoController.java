package com.seniorlabs.resumos.resumo;

import com.seniorlabs.resumos.resumo.ResumoDtos.Direcao;
import com.seniorlabs.resumos.resumo.ResumoDtos.FiltroBusca;
import com.seniorlabs.resumos.resumo.ResumoDtos.Ordenacao;
import com.seniorlabs.resumos.resumo.ResumoDtos.PaginaBusca;
import com.seniorlabs.resumos.resumo.ResumoDtos.ResumoRequest;
import com.seniorlabs.resumos.resumo.ResumoDtos.ResumoResponse;
import com.seniorlabs.resumos.resumo.ResumoService.ResultadoSalvar;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "Resumos")
public class ResumoController {

    private final ResumoService service;

    public ResumoController(ResumoService service) {
        this.service = service;
    }

    @GetMapping("/aulas/{aulaId}/resumo")
    @Operation(summary = "Obtém o resumo de uma aula")
    public ResumoResponse buscarPorAula(@PathVariable Long aulaId) {
        return service.buscarPorAula(aulaId);
    }

    @PutMapping("/aulas/{aulaId}/resumo")
    @Operation(summary = "Cria ou substitui o resumo de uma aula (201 ao criar, 200 ao substituir)")
    public ResponseEntity<ResumoResponse> salvar(@PathVariable Long aulaId, @Valid @RequestBody ResumoRequest request) {
        ResultadoSalvar resultado = service.salvar(aulaId, request);
        return ResponseEntity.status(resultado.criado() ? HttpStatus.CREATED : HttpStatus.OK).body(resultado.resumo());
    }

    @DeleteMapping("/aulas/{aulaId}/resumo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Exclui o resumo de uma aula")
    public void excluir(@PathVariable Long aulaId) {
        service.excluirPorAula(aulaId);
    }

    @GetMapping("/resumos")
    @Operation(summary = "Busca resumos por texto completo (título e conteúdo), com filtros e ordenação")
    public PaginaBusca buscar(
            @Parameter(description = "Texto livre. Aceita \"frase exata\", OR e -exclusão")
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long disciplinaId,
            @RequestParam(required = false) Long aulaId,
            @Parameter(description = "Retorna resumos que possuem TODAS as tags informadas")
            @RequestParam(required = false) List<String> tags,
            @RequestParam(defaultValue = "RELEVANCIA") Ordenacao ordenacao,
            @RequestParam(defaultValue = "DESC") Direcao direcao,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return service.buscar(new FiltroBusca(q, disciplinaId, aulaId, tags, ordenacao, direcao, pagina, tamanho));
    }

    @GetMapping("/tags")
    @Operation(summary = "Lista todas as tags usadas nos resumos (para o filtro)")
    public List<String> tags() {
        return service.listarTags();
    }
}

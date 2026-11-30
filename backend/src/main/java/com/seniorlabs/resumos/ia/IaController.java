package com.seniorlabs.resumos.ia;

import com.seniorlabs.resumos.ia.IaDtos.GerarPorTemaRequest;
import com.seniorlabs.resumos.ia.IaDtos.ResumirTextoRequest;
import com.seniorlabs.resumos.ia.IaDtos.ResumoGeradoResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoints do assistente de IA. São "sem estado": apenas geram o texto. O usuário revisa e salva
 * pelo endpoint PUT /api/aulas/{aulaId}/resumo, o mesmo usado para resumos manuais.
 */
@RestController
@RequestMapping("/api/ia/resumos")
@Tag(name = "Assistente de IA")
public class IaController {

    private final IaService service;

    public IaController(IaService service) {
        this.service = service;
    }

    @PostMapping("/texto")
    @Operation(summary = "Gera um resumo a partir de um texto (ex.: texto extraído de um arquivo)")
    public ResumoGeradoResponse resumirTexto(@Valid @RequestBody ResumirTextoRequest request) {
        return service.resumirTexto(request.texto(), request.aulaId());
    }

    @PostMapping("/tema")
    @Operation(summary = "Gera um resumo a partir de um tema")
    public ResumoGeradoResponse gerarPorTema(@Valid @RequestBody GerarPorTemaRequest request) {
        return service.gerarPorTema(request.tema(), request.aulaId());
    }
}

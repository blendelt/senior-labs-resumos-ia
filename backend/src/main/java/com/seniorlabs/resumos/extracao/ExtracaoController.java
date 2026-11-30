package com.seniorlabs.resumos.extracao;

import com.seniorlabs.resumos.shared.error.ArquivoInvalidoException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

@RestController
@RequestMapping("/api/extracoes")
@Tag(name = "Extração de texto")
public class ExtracaoController {

    private final TextExtractionService service;

    public ExtracaoController(TextExtractionService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Extrai o texto de um arquivo PDF, DOCX ou TXT (não salva nada; usado na pré-visualização)")
    public ExtracaoResponse extrair(@RequestPart("arquivo") MultipartFile arquivo) throws IOException {
        if (arquivo.isEmpty()) {
            throw new ArquivoInvalidoException("O arquivo enviado está vazio.");
        }
        return service.extrair(arquivo.getOriginalFilename(), arquivo.getInputStream());
    }
}

package com.seniorlabs.resumos.extracao;

import com.seniorlabs.resumos.shared.error.ArquivoInvalidoException;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.PagedText;
import org.apache.tika.metadata.TikaCoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Extrai o texto de PDF, DOCX e TXT com Apache Tika, detectando o tipo pelo conteúdo. */
@Service
public class TextExtractionService {

    private static final Logger log = LoggerFactory.getLogger(TextExtractionService.class);

    static final Map<String, String> TIPOS_SUPORTADOS = Map.of(
            "application/pdf", "PDF",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX",
            "text/plain", "TXT");

    private final Tika tika = new Tika();
    private final int maxCaracteres;

    public TextExtractionService(@Value("${app.extracao.max-caracteres:600000}") int maxCaracteres) {
        this.maxCaracteres = maxCaracteres;
    }

    public ExtracaoResponse extrair(String nomeArquivo, InputStream conteudo) {
        String nome = nomeArquivo == null || nomeArquivo.isBlank() ? "arquivo" : nomeArquivo;
        try (InputStream in = new BufferedInputStream(conteudo)) {
            Metadata metadata = new Metadata();
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, nome);

            // detect() lê só o início do stream (mark/reset), então o mesmo stream segue para o parse
            String mime = tika.detect(in, metadata);
            String tipo = TIPOS_SUPORTADOS.get(mime);
            if (tipo == null) {
                throw new ArquivoInvalidoException(
                        "Formato não suportado (" + mime + "). Envie um arquivo PDF, DOCX ou TXT.");
            }

            // +1 para sabermos se o texto foi truncado
            String bruto = "TXT".equals(tipo)
                    ? lerTextoPuro(in)
                    : tika.parseToString(in, metadata, maxCaracteres + 1);
            boolean truncado = bruto.length() > maxCaracteres;
            String recortado = truncado ? bruto.substring(0, maxCaracteres) : bruto;
            if ("PDF".equals(tipo)) {
                recortado = TextoNormalizer.removerRuidoDePdf(recortado, paginas(metadata));
            }
            String texto = TextoNormalizer.normalizar(recortado);

            if (texto.isBlank()) {
                throw new ArquivoInvalidoException("Não foi possível extrair texto do arquivo. "
                        + "Se for um PDF escaneado (imagem), ele não possui texto selecionável.");
            }
            log.info("Texto extraído de '{}' ({}): {} caracteres{}", nome, tipo, texto.length(),
                    truncado ? " (truncado)" : "");
            return new ExtracaoResponse(nome, tipo, texto, texto.length(),
                    TextoNormalizer.contarPalavras(texto), truncado);
        } catch (IOException | TikaException e) {
            throw new ArquivoInvalidoException("Não foi possível ler o arquivo '" + nome
                    + "'. Verifique se ele não está corrompido ou protegido por senha.", e);
        }
    }

    private static int paginas(Metadata metadata) {
        Integer paginas = metadata.getInt(PagedText.N_PAGES);
        return paginas == null ? 0 : paginas;
    }

    /** UTF-8 estrito com fallback para Windows-1252: detecção estatística de charset erra em textos curtos. */
    static String lerTextoPuro(InputStream in) throws IOException {
        byte[] bytes = in.readAllBytes();
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString()
                    .replaceFirst("^﻿", ""); // remove BOM
        } catch (CharacterCodingException e) {
            return new String(bytes, Charset.forName("windows-1252"));
        }
    }
}

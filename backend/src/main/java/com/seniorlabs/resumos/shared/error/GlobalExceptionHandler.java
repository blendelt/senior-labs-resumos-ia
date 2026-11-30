package com.seniorlabs.resumos.shared.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converte exceções em respostas RFC 7807 (application/problem+json).
 * Estende {@link ResponseEntityExceptionHandler} para que as exceções padrão do Spring MVC
 * (404, 405, corpo inválido, upload grande demais...) mantenham o status HTTP correto.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail naoEncontrado(RecursoNaoEncontradoException ex) {
        return problema(HttpStatus.NOT_FOUND, "Recurso não encontrado", ex.getMessage());
    }

    @ExceptionHandler(RegraNegocioException.class)
    public ProblemDetail regraNegocio(RegraNegocioException ex) {
        return problema(HttpStatus.CONFLICT, "Regra de negócio violada", ex.getMessage());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail integridade(DataIntegrityViolationException ex) {
        log.warn("Violação de integridade: {}", ex.getMostSpecificCause().getMessage());
        return problema(HttpStatus.CONFLICT, "Conflito de dados",
                "A operação viola uma restrição de dados (registro duplicado ou relacionado).");
    }

    @ExceptionHandler(ArquivoInvalidoException.class)
    public ProblemDetail arquivoInvalido(ArquivoInvalidoException ex) {
        return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Arquivo inválido", ex.getMessage());
    }

    @ExceptionHandler(IaTimeoutException.class)
    public ProblemDetail iaTimeout(IaTimeoutException ex) {
        log.warn("Timeout no Content Generator: {}", ex.getMessage());
        return problema(HttpStatus.GATEWAY_TIMEOUT, "Assistente de IA demorou para responder", ex.getMessage());
    }

    @ExceptionHandler(IaIndisponivelException.class)
    public ProblemDetail iaIndisponivel(IaIndisponivelException ex) {
        log.error("Falha no Content Generator: {}", ex.getMessage(), ex);
        return problema(HttpStatus.BAD_GATEWAY, "Assistente de IA indisponível", ex.getMessage());
    }

    @ExceptionHandler(LimiteRequisicoesException.class)
    public ResponseEntity<ProblemDetail> limite(LimiteRequisicoesException ex) {
        ProblemDetail body = problema(HttpStatus.TOO_MANY_REQUESTS, "Muitas requisições", ex.getMessage());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getSegundosParaLiberar()))
                .body(body);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail argumentoInvalido(IllegalArgumentException ex) {
        return problema(HttpStatus.BAD_REQUEST, "Requisição inválida", ex.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail inesperado(Exception ex) {
        log.error("Erro inesperado", ex);
        return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno",
                "Ocorreu um erro inesperado. Tente novamente mais tarde.");
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
                                                                  HttpHeaders headers,
                                                                  HttpStatusCode status,
                                                                  WebRequest request) {
        Map<String, String> erros = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> erros.putIfAbsent(e.getField(), e.getDefaultMessage()));
        ProblemDetail body = problema(HttpStatus.BAD_REQUEST, "Dados inválidos",
                "Um ou mais campos estão inválidos.");
        body.setProperty("erros", erros);
        return ResponseEntity.badRequest().body(body);
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detalhe);
        pd.setTitle(titulo);
        return pd;
    }
}

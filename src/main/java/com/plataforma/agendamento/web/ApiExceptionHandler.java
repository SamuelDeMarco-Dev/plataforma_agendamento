package com.plataforma.agendamento.web;

import com.plataforma.agendamento.application.ServicoNaoEncontradoException;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Converte exceções da API de serviços em {@link ErroResponse}.
 */
@RestControllerAdvice(assignableTypes = ServicoController.class)
public class ApiExceptionHandler {

    /**
     * Trata recurso inexistente.
     *
     * @param ex exceção
     * @return 404
     */
    @ExceptionHandler(ServicoNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> naoEncontrado(ServicoNaoEncontradoException ex) {
        return erro(HttpStatus.NOT_FOUND, ex.getMessage(), Map.of());
    }

    /**
     * Trata falhas de Bean Validation.
     *
     * @param ex exceção
     * @return 400 com erros por campo
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResponse> validacao(MethodArgumentNotValidException ex) {
        Map<String, String> campos = new LinkedHashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            campos.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        return erro(HttpStatus.BAD_REQUEST, "Dados inválidos", campos);
    }

    /**
     * Trata corpo JSON ilegível.
     *
     * @param ex exceção
     * @return 400
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResponse> corpoInvalido(HttpMessageNotReadableException ex) {
        return erro(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido", Map.of());
    }

    private ResponseEntity<ErroResponse> erro(HttpStatus status, String mensagem, Map<String, String> campos) {
        return ResponseEntity.status(status).body(new ErroResponse(OffsetDateTime.now(), status.value(),
                status.getReasonPhrase(), mensagem, campos));
    }
}

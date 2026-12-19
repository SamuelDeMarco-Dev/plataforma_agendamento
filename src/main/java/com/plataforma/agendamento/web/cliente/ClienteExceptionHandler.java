package com.plataforma.agendamento.web.cliente;

import com.plataforma.agendamento.application.cliente.ClienteNaoEncontradoException;
import com.plataforma.agendamento.application.cliente.EmailJaCadastradoException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduz erros da API de clientes em respostas {@link ProblemDetail}.
 */
@RestControllerAdvice(assignableTypes = ClienteController.class)
public class ClienteExceptionHandler {

    /**
     * Cliente inexistente: 404.
     *
     * @param ex exceção
     * @return o problema
     */
    @ExceptionHandler(ClienteNaoEncontradoException.class)
    public ProblemDetail naoEncontrado(ClienteNaoEncontradoException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    /**
     * E-mail duplicado: 409.
     *
     * @param ex exceção
     * @return o problema
     */
    @ExceptionHandler(EmailJaCadastradoException.class)
    public ProblemDetail emailDuplicado(EmailJaCadastradoException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    /**
     * Dados inválidos: 400 com os erros por campo.
     *
     * @param ex exceção
     * @return o problema
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail invalido(MethodArgumentNotValidException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Dados inválidos");
        Map<String, String> erros = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> erros.putIfAbsent(e.getField(), e.getDefaultMessage()));
        problema.setProperty("erros", erros);
        return problema;
    }
}

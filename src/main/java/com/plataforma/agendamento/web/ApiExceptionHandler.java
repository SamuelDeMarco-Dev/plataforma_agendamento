package com.plataforma.agendamento.web;

import com.plataforma.agendamento.application.ServicoNaoEncontradoException;
import com.plataforma.agendamento.application.agendamento.AgendamentoNaoEncontradoException;
import com.plataforma.agendamento.application.agendamento.ConflitoAgendamentoException;
import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import com.plataforma.agendamento.application.agendamento.TransicaoStatusInvalidaException;
import com.plataforma.agendamento.application.bloqueio.BloqueioAgendaNaoEncontradoException;
import com.plataforma.agendamento.application.cliente.AgendamentoDeOutraContaException;
import com.plataforma.agendamento.application.cliente.ClienteNaoEncontradoException;
import com.plataforma.agendamento.application.cliente.EmailJaCadastradoException;
import com.plataforma.agendamento.web.publico.LimiteRequisicoesExcedidoException;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

/**
 * Tratamento global de erros da API: toda falha vira um {@link ErroResponse}.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    /**
     * Recurso inexistente: 404.
     *
     * @param ex exceção
     * @return 404
     */
    @ExceptionHandler({ServicoNaoEncontradoException.class, ClienteNaoEncontradoException.class,
        AgendamentoNaoEncontradoException.class, BloqueioAgendaNaoEncontradoException.class})
    public ResponseEntity<ErroResponse> naoEncontrado(RuntimeException ex) {
        return erro(HttpStatus.NOT_FOUND, ex.getMessage(), Map.of());
    }

    /**
     * Conflito de estado (e-mail duplicado, sobreposição de agendamento, transição de status inválida): 409.
     *
     * @param ex exceção
     * @return 409
     */
    @ExceptionHandler({EmailJaCadastradoException.class, ConflitoAgendamentoException.class,
        TransicaoStatusInvalidaException.class, AgendamentoDeOutraContaException.class})
    public ResponseEntity<ErroResponse> conflito(RuntimeException ex) {
        return erro(HttpStatus.CONFLICT, ex.getMessage(), Map.of());
    }

    /**
     * Regra de negócio violada: 422.
     *
     * @param ex exceção
     * @return 422
     */
    @ExceptionHandler(RegraAgendamentoException.class)
    public ResponseEntity<ErroResponse> regra(RegraAgendamentoException ex) {
        return erro(HttpStatus.UNPROCESSABLE_ENTITY, ex.getMessage(), Map.of());
    }

    /**
     * Limite de requisições por IP excedido: 429 com cabeçalho {@code Retry-After}.
     *
     * @param ex exceção
     * @return 429
     */
    @ExceptionHandler(LimiteRequisicoesExcedidoException.class)
    public ResponseEntity<ErroResponse> limiteExcedido(LimiteRequisicoesExcedidoException ex) {
        HttpStatus status = HttpStatus.TOO_MANY_REQUESTS;
        return ResponseEntity.status(status)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSegundos()))
                .body(new ErroResponse(OffsetDateTime.now(), status.value(),
                        status.getReasonPhrase(), ex.getMessage(), Map.of()));
    }

    /**
     * Ausência de token, token inválido/expirado ou credenciais incorretas: 401.
     *
     * @param ex exceção
     * @return 401
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErroResponse> naoAutenticado(AuthenticationException ex) {
        return erro(HttpStatus.UNAUTHORIZED, "Autenticação necessária ou inválida", Map.of());
    }

    /**
     * Usuário autenticado sem o papel exigido: 403.
     *
     * @param ex exceção
     * @return 403
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErroResponse> acessoNegado(AccessDeniedException ex) {
        return erro(HttpStatus.FORBIDDEN, "Acesso negado", Map.of());
    }

    /**
     * Erros sinalizados com {@link ResponseStatusException}: mantém o status.
     *
     * @param ex exceção
     * @return status da exceção
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErroResponse> status(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String mensagem = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();
        return erro(status, mensagem, Map.of());
    }

    /**
     * Falhas de Bean Validation: 400 com erros por campo.
     *
     * @param ex exceção
     * @return 400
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
     * Corpo JSON ilegível: 400.
     *
     * @param ex exceção
     * @return 400
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResponse> corpoInvalido(HttpMessageNotReadableException ex) {
        return erro(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido", Map.of());
    }

    /**
     * Parâmetro de rota ou consulta com tipo/formato inválido: 400.
     *
     * @param ex exceção
     * @return 400
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErroResponse> parametroInvalido(MethodArgumentTypeMismatchException ex) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put(ex.getName(), "Valor inválido");
        return erro(HttpStatus.BAD_REQUEST, "Parâmetro inválido: " + ex.getName(), campos);
    }

    private ResponseEntity<ErroResponse> erro(HttpStatus status, String mensagem, Map<String, String> campos) {
        return ResponseEntity.status(status).body(new ErroResponse(OffsetDateTime.now(), status.value(),
                status.getReasonPhrase(), mensagem, campos));
    }
}

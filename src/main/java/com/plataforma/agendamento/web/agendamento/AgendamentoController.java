package com.plataforma.agendamento.web.agendamento;

import com.plataforma.agendamento.application.agendamento.AgendamentoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST de agendamentos ({@code /api/agendamentos}).
 */
@RestController
@Tag(name = "Agendamentos", description = "Criação, cancelamento e remarcação de agendamentos")
@RequestMapping("/api/agendamentos")
public class AgendamentoController {

    private final AgendamentoService service;

    /**
     * Cria o controller.
     *
     * @param service casos de uso de agendamentos
     */
    public AgendamentoController(AgendamentoService service) {
        this.service = service;
    }

    /**
     * Lista os agendamentos.
     *
     * @return agendamentos ordenados por início
     */
    @GetMapping
    public List<AgendamentoResponse> listar() {
        return service.listar().stream().map(AgendamentoResponse::de).toList();
    }

    /**
     * Busca um agendamento.
     *
     * @param id id
     * @return agendamento
     */
    @GetMapping("/{id}")
    public AgendamentoResponse buscar(@PathVariable Long id) {
        return AgendamentoResponse.de(service.buscar(id));
    }

    /**
     * Cria um agendamento.
     *
     * @param req dados
     * @return agendamento criado
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AgendamentoResponse criar(@Valid @RequestBody AgendamentoRequest req) {
        return AgendamentoResponse.de(
                service.criar(req.clienteId(), req.profissionalId(), req.servicoId(), req.inicio()));
    }

    /**
     * Cancela um agendamento.
     *
     * @param id id
     * @return agendamento cancelado
     */
    @PatchMapping("/{id}/cancelar")
    public AgendamentoResponse cancelar(@PathVariable Long id) {
        return AgendamentoResponse.de(service.cancelar(id));
    }

    /**
     * Remarca um agendamento ativo para um novo início.
     *
     * @param id id
     * @param req novo início
     * @return agendamento remarcado
     */
    @PatchMapping("/{id}/remarcar")
    public AgendamentoResponse remarcar(@PathVariable Long id, @Valid @RequestBody RemarcacaoRequest req) {
        return AgendamentoResponse.de(service.remarcar(id, req.inicio()));
    }
}

package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.agendamento.AgendamentoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * API pública (sem autenticação) para criação de agendamentos por nome e WhatsApp.
 */
@RestController
@Tag(name = "Público", description = "Consultas e agendamento abertos para o link público")
@RequestMapping("/api/publico/agendamentos")
public class AgendamentoPublicoController {

    private final AgendamentoService service;

    /**
     * Cria o controller.
     *
     * @param service casos de uso de agendamentos
     */
    public AgendamentoPublicoController(AgendamentoService service) {
        this.service = service;
    }

    /**
     * Cria um agendamento público reutilizando ou cadastrando a cliente pelo WhatsApp.
     *
     * @param request dados do agendamento público
     * @return agendamento confirmado
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cria um agendamento público por nome e WhatsApp (E.164 BR)")
    public AgendamentoPublicoResponse criar(@Valid @RequestBody AgendamentoPublicoRequest request) {
        return AgendamentoPublicoResponse.de(service.criarPublico(
                request.nome(), request.whatsapp(), request.profissionalId(), request.servicoId(), request.inicio()));
    }
}

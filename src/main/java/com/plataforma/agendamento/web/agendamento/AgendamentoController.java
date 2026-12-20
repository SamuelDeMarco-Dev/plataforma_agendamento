package com.plataforma.agendamento.web.agendamento;

import com.plataforma.agendamento.application.agendamento.AgendamentoService;
import com.plataforma.agendamento.application.agendamento.FiltroAgendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.web.PaginaResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST administrativa de agendamentos ({@code /api/agendamentos}).
 */
@RestController
@Tag(name = "Agendamentos",
        description = "Gestão, listagem filtrada, resumo diário e transições de status de agendamentos")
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
     * Lista agendamentos com filtros opcionais de dia ou período, profissional, status e paginação.
     *
     * @param data dia específico (ISO {@code yyyy-MM-dd}; exclusivo com {@code dataInicio}/{@code dataFim})
     * @param dataInicio início do período (inclusivo, ISO {@code yyyy-MM-dd})
     * @param dataFim fim do período (inclusivo, ISO {@code yyyy-MM-dd})
     * @param profissionalId filtro por profissional
     * @param status filtro por status
     * @param pagina índice da página (base 0; padrão 0)
     * @param tamanho quantidade máxima de itens por página (1 a 100; padrão 20)
     * @return página de agendamentos ordenados por início e id
     */
    @GetMapping
    public PaginaResponse<AgendamentoResponse> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) Long profissionalId,
            @RequestParam(required = false) StatusAgendamento status,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        FiltroAgendamento filtro = new FiltroAgendamento(data, dataInicio, dataFim, profissionalId, status);
        return PaginaResponse.de(service.listar(filtro, pagina, tamanho), AgendamentoResponse::de);
    }

    /**
     * Retorna o resumo consolidado dos agendamentos de um dia.
     *
     * @param data data de referência (ISO {@code yyyy-MM-dd}); padrão: hoje
     * @param profissionalId filtro opcional por profissional
     * @return totais por status e receitas prevista e realizada
     */
    @GetMapping("/resumo-dia")
    public ResumoDiaResponse resumoDia(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) Long profissionalId) {
        return ResumoDiaResponse.de(service.resumoDia(data, profissionalId));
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
     * Cancela um agendamento ativo.
     *
     * @param id id
     * @return agendamento cancelado
     */
    @PatchMapping("/{id}/cancelar")
    public AgendamentoResponse cancelar(@PathVariable Long id) {
        return AgendamentoResponse.de(service.cancelar(id));
    }

    /**
     * Marca um agendamento ativo como concluído.
     *
     * @param id id
     * @return agendamento concluído
     */
    @PatchMapping("/{id}/concluir")
    public AgendamentoResponse concluir(@PathVariable Long id) {
        return AgendamentoResponse.de(service.concluir(id));
    }

    /**
     * Marca um agendamento ativo como não compareceu.
     *
     * @param id id
     * @return agendamento atualizado
     */
    @PatchMapping("/{id}/nao-compareceu")
    public AgendamentoResponse marcarNaoCompareceu(@PathVariable Long id) {
        return AgendamentoResponse.de(service.marcarNaoCompareceu(id));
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

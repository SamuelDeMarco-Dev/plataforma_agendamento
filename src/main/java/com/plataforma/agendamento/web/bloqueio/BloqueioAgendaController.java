package com.plataforma.agendamento.web.bloqueio;

import com.plataforma.agendamento.application.bloqueio.BloqueioAgendaService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST administrativa de bloqueios de agenda ({@code /api/bloqueios}).
 */
@RestController
@Tag(name = "Bloqueios", description = "Cadastro de bloqueios de agenda para folgas, feriados e férias (ADMIN)")
@RequestMapping("/api/bloqueios")
public class BloqueioAgendaController {

    private final BloqueioAgendaService service;

    /**
     * Cria o controller.
     *
     * @param service casos de uso de bloqueios de agenda
     */
    public BloqueioAgendaController(BloqueioAgendaService service) {
        this.service = service;
    }

    /**
     * Lista os bloqueios de agenda ordenados por início.
     *
     * @return bloqueios cadastrados
     */
    @GetMapping
    public List<BloqueioAgendaResponse> listar() {
        return service.listar().stream().map(BloqueioAgendaResponse::de).toList();
    }

    /**
     * Busca um bloqueio de agenda pelo identificador.
     *
     * @param id identificador
     * @return bloqueio encontrado
     */
    @GetMapping("/{id}")
    public BloqueioAgendaResponse buscar(@PathVariable Long id) {
        return BloqueioAgendaResponse.de(service.buscar(id));
    }

    /**
     * Cadastra um bloqueio de agenda.
     *
     * @param request dados do bloqueio
     * @return 201 com o bloqueio criado e header {@code Location}
     */
    @PostMapping
    public ResponseEntity<BloqueioAgendaResponse> criar(@Valid @RequestBody BloqueioAgendaRequest request) {
        BloqueioAgendaResponse criado = BloqueioAgendaResponse.de(
                service.criar(request.profissionalId(), request.inicio(), request.fim(), request.motivo()));
        return ResponseEntity.created(URI.create("/api/bloqueios/" + criado.id())).body(criado);
    }

    /**
     * Atualiza um bloqueio de agenda.
     *
     * @param id identificador
     * @param request novos dados do bloqueio
     * @return bloqueio atualizado
     */
    @PutMapping("/{id}")
    public BloqueioAgendaResponse atualizar(@PathVariable Long id,
            @Valid @RequestBody BloqueioAgendaRequest request) {
        return BloqueioAgendaResponse.de(
                service.atualizar(id, request.profissionalId(), request.inicio(), request.fim(), request.motivo()));
    }

    /**
     * Remove um bloqueio de agenda.
     *
     * @param id identificador
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable Long id) {
        service.remover(id);
    }
}

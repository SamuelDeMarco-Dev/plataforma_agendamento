package com.plataforma.agendamento.web;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.HorarioResponse;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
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
 * API REST de profissionais ({@code /api/profissionais}) e seus horários de atendimento.
 */
@RestController
@Tag(name = "Profissionais", description = "Cadastro de profissionais e horários de atendimento (escrita: ADMIN)")
@RequestMapping("/api/profissionais")
public class ProfissionalController {

    private final ProfissionalService service;

    /**
     * Cria o controller.
     *
     * @param service casos de uso de profissionais
     */
    public ProfissionalController(ProfissionalService service) {
        this.service = service;
    }

    /**
     * Lista os profissionais.
     *
     * @return profissionais
     */
    @GetMapping
    public List<ProfissionalResponse> listar() {
        return service.listar();
    }

    /**
     * Busca um profissional.
     *
     * @param id identificador
     * @return profissional
     */
    @GetMapping("/{id}")
    public ProfissionalResponse buscar(@PathVariable Long id) {
        return service.buscar(id);
    }

    /**
     * Cria um profissional.
     *
     * @param req dados
     * @return profissional criado
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProfissionalResponse criar(@Valid @RequestBody ProfissionalRequest req) {
        return service.criar(req);
    }

    /**
     * Atualiza um profissional.
     *
     * @param id identificador
     * @param req dados
     * @return profissional atualizado
     */
    @PutMapping("/{id}")
    public ProfissionalResponse atualizar(@PathVariable Long id, @Valid @RequestBody ProfissionalRequest req) {
        return service.atualizar(id, req);
    }

    /**
     * Remove um profissional.
     *
     * @param id identificador
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable Long id) {
        service.remover(id);
    }

    /**
     * Lista os horários de atendimento.
     *
     * @param id identificador do profissional
     * @return horários
     */
    @GetMapping("/{id}/horarios")
    public List<HorarioResponse> listarHorarios(@PathVariable Long id) {
        return service.listarHorarios(id);
    }

    /**
     * Cadastra um horário de atendimento.
     *
     * @param id identificador do profissional
     * @param req dados do horário
     * @return horário criado
     */
    @PostMapping("/{id}/horarios")
    @ResponseStatus(HttpStatus.CREATED)
    public HorarioResponse adicionarHorario(@PathVariable Long id, @Valid @RequestBody HorarioRequest req) {
        return service.adicionarHorario(id, req);
    }

    /**
     * Remove um horário de atendimento.
     *
     * @param id identificador do profissional
     * @param horarioId identificador do horário
     */
    @DeleteMapping("/{id}/horarios/{horarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerHorario(@PathVariable Long id, @PathVariable Long horarioId) {
        service.removerHorario(id, horarioId);
    }
}

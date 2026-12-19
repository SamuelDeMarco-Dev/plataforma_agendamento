package com.plataforma.agendamento.web;

import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.domain.Servico;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API REST do CRUD de serviços em {@code /api/servicos}.
 */
@RestController
@Tag(name = "Serviços", description = "Cadastro de serviços (escrita: ADMIN)")
@RequestMapping("/api/servicos")
public class ServicoController {

    private final ServicoService service;

    /**
     * Cria o controller.
     *
     * @param service casos de uso de serviços
     */
    public ServicoController(ServicoService service) {
        this.service = service;
    }

    /**
     * Lista os serviços.
     *
     * @return lista de serviços
     */
    @GetMapping
    public List<ServicoResponse> listar() {
        return service.listar().stream().map(ServicoResponse::de).toList();
    }

    /**
     * Busca um serviço.
     *
     * @param id id do serviço
     * @return serviço
     */
    @GetMapping("/{id}")
    public ServicoResponse buscar(@PathVariable Long id) {
        return ServicoResponse.de(service.buscar(id));
    }

    /**
     * Cria um serviço.
     *
     * @param req dados validados
     * @return 201 com o serviço criado e header {@code Location}
     */
    @PostMapping
    public ResponseEntity<ServicoResponse> criar(@Valid @RequestBody ServicoRequest req) {
        Servico s = service.criar(req.nome(), req.descricao(), req.duracaoMinutos(), req.preco(),
                req.ativoOuPadrao());
        return ResponseEntity.created(URI.create("/api/servicos/" + s.getId())).body(ServicoResponse.de(s));
    }

    /**
     * Atualiza um serviço.
     *
     * @param id id do serviço
     * @param req dados validados
     * @return serviço atualizado
     */
    @PutMapping("/{id}")
    public ServicoResponse atualizar(@PathVariable Long id, @Valid @RequestBody ServicoRequest req) {
        return ServicoResponse.de(service.atualizar(id, req.nome(), req.descricao(), req.duracaoMinutos(),
                req.preco(), req.ativoOuPadrao()));
    }

    /**
     * Remove um serviço.
     *
     * @param id id do serviço
     * @return 204 sem corpo
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }
}

package com.plataforma.agendamento.web.cliente;

import com.plataforma.agendamento.application.cliente.ClienteService;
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
 * API REST de clientes ({@code /api/clientes}).
 */
@RestController
@Tag(name = "Clientes", description = "Cadastro de clientes (remoção: ADMIN)")
@RequestMapping("/api/clientes")
public class ClienteController {

    private final ClienteService service;

    /**
     * Cria o controller.
     *
     * @param service serviço de clientes
     */
    public ClienteController(ClienteService service) {
        this.service = service;
    }

    /**
     * Lista os clientes.
     *
     * @return clientes ordenados por nome
     */
    @GetMapping
    public List<ClienteResponse> listar() {
        return service.listar().stream().map(ClienteResponse::de).toList();
    }

    /**
     * Busca um cliente.
     *
     * @param id id
     * @return o cliente
     */
    @GetMapping("/{id}")
    public ClienteResponse buscar(@PathVariable Long id) {
        return ClienteResponse.de(service.buscar(id));
    }

    /**
     * Cadastra um cliente.
     *
     * @param request dados
     * @return 201 com o cliente criado
     */
    @PostMapping
    public ResponseEntity<ClienteResponse> criar(@Valid @RequestBody ClienteRequest request) {
        ClienteResponse criado = ClienteResponse.de(
                service.criar(request.nome(), request.email(), request.telefone()));
        return ResponseEntity.created(URI.create("/api/clientes/" + criado.id())).body(criado);
    }

    /**
     * Atualiza um cliente.
     *
     * @param id id
     * @param request dados
     * @return o cliente atualizado
     */
    @PutMapping("/{id}")
    public ClienteResponse atualizar(@PathVariable Long id, @Valid @RequestBody ClienteRequest request) {
        return ClienteResponse.de(service.atualizar(id, request.nome(), request.email(), request.telefone()));
    }

    /**
     * Remove um cliente.
     *
     * @param id id
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remover(@PathVariable Long id) {
        service.remover(id);
    }
}

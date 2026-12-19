package com.plataforma.agendamento.web.cliente;

import com.plataforma.agendamento.domain.cliente.Cliente;

/**
 * Representação de saída de um cliente.
 *
 * @param id id
 * @param nome nome
 * @param email e-mail
 * @param telefone telefone
 */
public record ClienteResponse(Long id, String nome, String email, String telefone) {

    /**
     * Converte a entidade.
     *
     * @param cliente entidade
     * @return a representação
     */
    public static ClienteResponse de(Cliente cliente) {
        return new ClienteResponse(cliente.getId(), cliente.getNome(), cliente.getEmail(), cliente.getTelefone());
    }
}

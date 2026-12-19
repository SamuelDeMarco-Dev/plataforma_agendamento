package com.plataforma.agendamento.domain.cliente;

import com.plataforma.agendamento.domain.Pessoa;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Cliente atendido pela plataforma.
 */
@Entity
@Table(name = "cliente")
public class Cliente extends Pessoa {

    /**
     * Construtor exigido pelo JPA.
     */
    protected Cliente() {
    }

    /**
     * Cria um cliente.
     *
     * @param nome nome completo
     * @param email e-mail (único)
     * @param telefone telefone de contato
     */
    public Cliente(String nome, String email, String telefone) {
        super(nome, email, telefone);
    }

    /**
     * Atualiza os dados do cliente.
     *
     * @param novoNome nome completo
     * @param novoEmail e-mail (único)
     * @param novoTelefone telefone de contato
     */
    public final void atualizar(String novoNome, String novoEmail, String novoTelefone) {
        atualizarDadosPessoais(novoNome, novoEmail, novoTelefone);
    }

    @Override
    public String getPapelDescricao() {
        return "Cliente";
    }
}

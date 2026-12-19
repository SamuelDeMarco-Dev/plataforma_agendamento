package com.plataforma.agendamento.domain.cliente;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Cliente atendido pela plataforma.
 */
@Entity
@Table(name = "cliente")
public class Cliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 160, unique = true)
    private String email;

    @Column(nullable = false, length = 20)
    private String telefone;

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
        atualizar(nome, email, telefone);
    }

    /**
     * Atualiza os dados do cliente.
     *
     * @param novoNome nome completo
     * @param novoEmail e-mail (único)
     * @param novoTelefone telefone de contato
     */
    public final void atualizar(String novoNome, String novoEmail, String novoTelefone) {
        this.nome = novoNome;
        this.email = novoEmail;
        this.telefone = novoTelefone;
    }

    /**
     * Identificador.
     *
     * @return o id, ou {@code null} se ainda não persistido
     */
    public Long getId() {
        return id;
    }

    /**
     * Nome do cliente.
     *
     * @return o nome
     */
    public String getNome() {
        return nome;
    }

    /**
     * E-mail do cliente.
     *
     * @return o e-mail
     */
    public String getEmail() {
        return email;
    }

    /**
     * Telefone do cliente.
     *
     * @return o telefone
     */
    public String getTelefone() {
        return telefone;
    }
}

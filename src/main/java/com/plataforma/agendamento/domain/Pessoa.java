package com.plataforma.agendamento.domain;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;

/**
 * Pessoa da plataforma (base de {@code Cliente} e {@code Profissional}): identificador, nome,
 * e-mail e telefone/WhatsApp.
 */
@MappedSuperclass
public abstract class Pessoa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 160, unique = true)
    private String email;

    @Column(length = 20)
    private String telefone;

    /**
     * Construtor exigido pelo JPA.
     */
    protected Pessoa() {
    }

    /**
     * Cria uma pessoa.
     *
     * @param nome nome
     * @param email e-mail único
     * @param telefone telefone/WhatsApp (pode ser nulo)
     */
    protected Pessoa(String nome, String email, String telefone) {
        atualizarDadosPessoais(nome, email, telefone);
    }

    /**
     * Atualiza os dados pessoais.
     *
     * @param novoNome nome
     * @param novoEmail e-mail único
     * @param novoTelefone telefone/WhatsApp (pode ser nulo)
     */
    protected final void atualizarDadosPessoais(String novoNome, String novoEmail, String novoTelefone) {
        this.nome = novoNome;
        this.email = novoEmail;
        this.telefone = novoTelefone;
    }

    /**
     * Retorna o identificador.
     *
     * @return o id, ou {@code null} se ainda não persistido
     */
    public Long getId() {
        return id;
    }

    /**
     * Retorna o nome.
     *
     * @return o nome
     */
    public String getNome() {
        return nome;
    }

    /**
     * Retorna o e-mail.
     *
     * @return o e-mail
     */
    public String getEmail() {
        return email;
    }

    /**
     * Retorna o telefone/WhatsApp.
     *
     * @return o telefone, ou {@code null}
     */
    public String getTelefone() {
        return telefone;
    }

    /**
     * Descreve o papel da pessoa na plataforma (polimorfismo).
     *
     * @return rótulo do papel
     */
    public abstract String getPapelDescricao();
}

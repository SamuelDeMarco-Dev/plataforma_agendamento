package com.plataforma.agendamento.web.admin;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Formulário MVC para cadastro rápido de cliente na tela de gestão de agendamentos.
 */
public class ClienteRapidoForm {

    @NotBlank(message = "Informe o nome do cliente")
    @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres")
    private String nome;

    @NotBlank(message = "Informe o e-mail do cliente")
    @Email(message = "Informe um e-mail válido")
    @Size(max = 180, message = "O e-mail deve ter no máximo 180 caracteres")
    private String email;

    @NotBlank(message = "Informe o telefone ou WhatsApp")
    @Size(max = 30, message = "O telefone deve ter no máximo 30 caracteres")
    private String telefone;

    /**
     * Cria um formulário vazio.
     */
    public ClienteRapidoForm() {
    }

    /**
     * Retorna o nome.
     *
     * @return nome
     */
    public String getNome() {
        return nome;
    }

    /**
     * Define o nome.
     *
     * @param nome nome
     */
    public void setNome(String nome) {
        this.nome = nome;
    }

    /**
     * Retorna o e-mail.
     *
     * @return e-mail
     */
    public String getEmail() {
        return email;
    }

    /**
     * Define o e-mail.
     *
     * @param email e-mail
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /**
     * Retorna o telefone.
     *
     * @return telefone
     */
    public String getTelefone() {
        return telefone;
    }

    /**
     * Define o telefone.
     *
     * @param telefone telefone
     */
    public void setTelefone(String telefone) {
        this.telefone = telefone;
    }
}

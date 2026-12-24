package com.plataforma.agendamento.domain.cliente;

import com.plataforma.agendamento.domain.Pessoa;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * Cliente atendido pela plataforma.
 */
@Entity
@Table(name = "cliente")
@AttributeOverride(name = "email", column = @Column(name = "email", nullable = true, length = 160, unique = true))
public class Cliente extends Pessoa {

    @Column(name = "google_subject", length = 64, unique = true)
    private String googleSubject;

    /**
     * Construtor exigido pelo JPA.
     */
    protected Cliente() {
    }

    /**
     * Cria um cliente.
     *
     * @param nome nome completo
     * @param email e-mail opcional (único quando informado)
     * @param telefone telefone/WhatsApp de contato
     */
    public Cliente(String nome, String email, String telefone) {
        super(nome, email, telefone);
    }

    /**
     * Atualiza os dados do cliente.
     *
     * @param novoNome nome completo
     * @param novoEmail e-mail opcional (único quando informado)
     * @param novoTelefone telefone/WhatsApp de contato
     */
    public final void atualizar(String novoNome, String novoEmail, String novoTelefone) {
        atualizarDadosPessoais(novoNome, novoEmail, novoTelefone);
    }

    /**
     * Identificador (subject) da conta Google vinculada, quando o cliente já entrou com Google.
     *
     * @return subject do Google, ou {@code null}
     */
    public String getGoogleSubject() {
        return googleSubject;
    }

    /**
     * Vincula a conta Google ao cliente.
     *
     * @param subject identificador (subject) do Google
     */
    public void vincularGoogle(String subject) {
        this.googleSubject = subject;
    }

    @Override
    public String getPapelDescricao() {
        return "Cliente";
    }
}

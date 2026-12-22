package com.plataforma.agendamento.domain.usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Usuário autenticável, autenticado via Google SSO.
 */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160, unique = true)
    private String email;

    @Column(length = 160)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Papel papel;

    @Column(nullable = false)
    private boolean dono;

    /**
     * Construtor exigido pelo JPA.
     */
    protected Usuario() {
    }

    /**
     * Cria um usuário.
     *
     * @param email e-mail (único)
     * @param nome nome de exibição
     * @param papel papel de acesso
     */
    public Usuario(String email, String nome, Papel papel) {
        this.email = email;
        this.nome = nome;
        this.papel = papel;
    }

    /**
     * Identificador.
     *
     * @return id
     */
    public Long getId() {
        return id;
    }

    /**
     * E-mail de login.
     *
     * @return e-mail
     */
    public String getEmail() {
        return email;
    }

    /**
     * Nome de exibição.
     *
     * @return nome
     */
    public String getNome() {
        return nome;
    }

    /**
     * Atualiza nome e papel a cada login.
     *
     * @param novoNome nome vindo do Google
     * @param novoPapel papel atual
     */
    public void atualizar(String novoNome, Papel novoPapel) {
        this.nome = novoNome;
        this.papel = novoPapel;
    }

    /**
     * Papel de acesso.
     *
     * @return papel
     */
    public Papel getPapel() {
        return papel;
    }

    /**
     * Indica se é o dono do estabelecimento (primeiro administrador registrado).
     *
     * @return {@code true} se for o dono
     */
    public boolean isDono() {
        return dono;
    }

    /**
     * Marca ou desmarca o usuário como dono do estabelecimento.
     *
     * @param valor {@code true} para marcar como dono
     */
    public void setDono(boolean valor) {
        this.dono = valor;
    }

    /**
     * Altera o papel de acesso.
     *
     * @param novoPapel papel desejado
     */
    public void setPapel(Papel novoPapel) {
        this.papel = novoPapel;
    }
}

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
 * Usuário autenticável, com senha armazenada como hash.
 */
@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 160, unique = true)
    private String email;

    @Column(name = "senha_hash", nullable = false, length = 100)
    private String senhaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Papel papel;

    /**
     * Construtor exigido pelo JPA.
     */
    protected Usuario() {
    }

    /**
     * Cria um usuário.
     *
     * @param email e-mail (login, único)
     * @param senhaHash hash da senha
     * @param papel papel de acesso
     */
    public Usuario(String email, String senhaHash, Papel papel) {
        this.email = email;
        this.senhaHash = senhaHash;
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
     * Hash da senha.
     *
     * @return hash
     */
    public String getSenhaHash() {
        return senhaHash;
    }

    /**
     * Papel de acesso.
     *
     * @return papel
     */
    public Papel getPapel() {
        return papel;
    }
}

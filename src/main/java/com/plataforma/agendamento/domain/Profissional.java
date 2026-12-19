package com.plataforma.agendamento.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;

/**
 * Profissional que presta atendimentos e os serviços que ele atende.
 */
@Entity
@Table(name = "profissional")
public class Profissional {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 160, unique = true)
    private String email;

    @Column(nullable = false)
    private boolean ativo = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "profissional_servico", joinColumns = @JoinColumn(name = "profissional_id"))
    @Column(name = "servico_id")
    private Set<Long> servicoIds = new HashSet<>();

    /**
     * Construtor exigido pelo JPA.
     */
    protected Profissional() {
    }

    /**
     * Cria um profissional.
     *
     * @param nome nome do profissional
     * @param email e-mail único do profissional
     * @param ativo se o profissional está ativo
     * @param servicoIds identificadores dos serviços atendidos
     */
    public Profissional(String nome, String email, boolean ativo, Set<Long> servicoIds) {
        atualizar(nome, email, ativo, servicoIds);
    }

    /**
     * Atualiza os dados do profissional.
     *
     * @param novoNome nome do profissional
     * @param novoEmail e-mail único do profissional
     * @param novoAtivo se o profissional está ativo
     * @param novosServicoIds identificadores dos serviços atendidos
     */
    public final void atualizar(String novoNome, String novoEmail, boolean novoAtivo, Set<Long> novosServicoIds) {
        this.nome = novoNome;
        this.email = novoEmail;
        this.ativo = novoAtivo;
        this.servicoIds.clear();
        if (novosServicoIds != null) {
            this.servicoIds.addAll(novosServicoIds);
        }
    }

    /**
     * Retorna o identificador.
     *
     * @return identificador
     */
    public Long getId() {
        return id;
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
     * Retorna o e-mail.
     *
     * @return e-mail
     */
    public String getEmail() {
        return email;
    }

    /**
     * Indica se está ativo.
     *
     * @return {@code true} se ativo
     */
    public boolean isAtivo() {
        return ativo;
    }

    /**
     * Retorna os identificadores dos serviços atendidos.
     *
     * @return cópia imutável dos identificadores
     */
    public Set<Long> getServicoIds() {
        return Set.copyOf(servicoIds);
    }
}

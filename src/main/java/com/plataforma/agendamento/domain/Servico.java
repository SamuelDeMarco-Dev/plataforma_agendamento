package com.plataforma.agendamento.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/**
 * Serviço oferecido pela plataforma (ex.: manicure, pedicure).
 */
@Entity
@Table(name = "servico")
public class Servico {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    @Column(length = 500)
    private String descricao;

    @Column(name = "duracao_minutos", nullable = false)
    private Integer duracaoMinutos;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal preco;

    @Column(nullable = false)
    private boolean ativo = true;

    /**
     * Construtor exigido pelo JPA.
     */
    protected Servico() {
    }

    /**
     * Cria um serviço com os dados informados.
     *
     * @param nome nome do serviço
     * @param descricao descrição opcional
     * @param duracaoMinutos duração em minutos
     * @param preco preço do serviço
     * @param ativo se o serviço está disponível
     */
    public Servico(String nome, String descricao, Integer duracaoMinutos, BigDecimal preco, boolean ativo) {
        atualizar(nome, descricao, duracaoMinutos, preco, ativo);
    }

    /**
     * Atualiza todos os dados do serviço.
     *
     * @param novoNome nome do serviço
     * @param novaDescricao descrição opcional
     * @param novaDuracao duração em minutos
     * @param novoPreco preço do serviço
     * @param novoAtivo se o serviço está disponível
     */
    public final void atualizar(String novoNome, String novaDescricao, Integer novaDuracao,
            BigDecimal novoPreco, boolean novoAtivo) {
        this.nome = novoNome;
        this.descricao = novaDescricao;
        this.duracaoMinutos = novaDuracao;
        this.preco = novoPreco;
        this.ativo = novoAtivo;
    }

    /**
     * Retorna o identificador.
     *
     * @return id gerado pelo banco
     */
    public Long getId() {
        return id;
    }

    /**
     * Retorna o nome.
     *
     * @return nome do serviço
     */
    public String getNome() {
        return nome;
    }

    /**
     * Retorna a descrição.
     *
     * @return descrição, possivelmente nula
     */
    public String getDescricao() {
        return descricao;
    }

    /**
     * Retorna a duração.
     *
     * @return duração em minutos
     */
    public Integer getDuracaoMinutos() {
        return duracaoMinutos;
    }

    /**
     * Retorna o preço.
     *
     * @return preço do serviço
     */
    public BigDecimal getPreco() {
        return preco;
    }

    /**
     * Indica se o serviço está ativo.
     *
     * @return {@code true} se disponível
     */
    public boolean isAtivo() {
        return ativo;
    }
}

package com.plataforma.agendamento.domain.agendamento;

import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.cliente.Cliente;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;

/**
 * Agendamento de um serviço para um cliente com um profissional.
 * O fim é calculado a partir da duração do serviço.
 */
@Entity
@Table(name = "agendamento")
public class Agendamento {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TAMANHO_BYTES_TOKEN = 24;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "profissional_id", nullable = false)
    private Profissional profissional;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "servico_id", nullable = false)
    private Servico servico;

    @Column(nullable = false)
    private LocalDateTime inicio;

    @Column(nullable = false)
    private LocalDateTime fim;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusAgendamento status;

    @Column(name = "token_publico", nullable = false, unique = true, length = 64)
    private String tokenPublico;

    /**
     * Construtor exigido pelo JPA.
     */
    protected Agendamento() {
    }

    /**
     * Cria um agendamento com status {@link StatusAgendamento#AGENDADO}.
     *
     * @param cliente cliente
     * @param profissional profissional
     * @param servico serviço (define a duração)
     * @param inicio data e hora de início
     */
    public Agendamento(Cliente cliente, Profissional profissional, Servico servico, LocalDateTime inicio) {
        this.cliente = cliente;
        this.profissional = profissional;
        this.servico = servico;
        this.inicio = inicio;
        this.fim = calcularFim(inicio, servico);
        this.status = StatusAgendamento.AGENDADO;
        this.tokenPublico = gerarTokenPublico();
    }

    /**
     * Gera um token público não adivinhável (192 bits aleatórios codificados em Base64 URL-safe).
     *
     * @return token único para uso em URLs de autoatendimento
     */
    public static String gerarTokenPublico() {
        byte[] bytes = new byte[TAMANHO_BYTES_TOKEN];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Calcula o fim de um atendimento a partir da duração do serviço.
     *
     * @param inicio início
     * @param servico serviço
     * @return fim
     */
    public static LocalDateTime calcularFim(LocalDateTime inicio, Servico servico) {
        return inicio.plusMinutes(servico.getDuracaoMinutos());
    }

    /**
     * Indica se o agendamento está ativo ({@link StatusAgendamento#AGENDADO}).
     *
     * @return {@code true} se ativo
     */
    public boolean isAtivo() {
        return status == StatusAgendamento.AGENDADO;
    }

    /**
     * Cancela o agendamento, liberando o horário. Só é válido a partir de {@link StatusAgendamento#AGENDADO}.
     *
     * @throws IllegalStateException se não estiver ativo
     */
    public void cancelar() {
        exigirAtivo();
        this.status = StatusAgendamento.CANCELADO;
    }

    /**
     * Marca o agendamento como {@link StatusAgendamento#CONCLUIDO}. Só é válido a partir de
     * {@link StatusAgendamento#AGENDADO}.
     *
     * @throws IllegalStateException se não estiver ativo
     */
    public void concluir() {
        exigirAtivo();
        this.status = StatusAgendamento.CONCLUIDO;
    }

    /**
     * Marca o agendamento como {@link StatusAgendamento#NAO_COMPARECEU}. Só é válido a partir de
     * {@link StatusAgendamento#AGENDADO}.
     *
     * @throws IllegalStateException se não estiver ativo
     */
    public void marcarNaoCompareceu() {
        exigirAtivo();
        this.status = StatusAgendamento.NAO_COMPARECEU;
    }

    /**
     * Move o agendamento para um novo início, recalculando o fim. Só é válido se ativo.
     *
     * @param novoInicio novo início
     * @throws IllegalStateException se não estiver ativo
     */
    public void remarcar(LocalDateTime novoInicio) {
        exigirAtivo();
        this.inicio = novoInicio;
        this.fim = calcularFim(novoInicio, servico);
    }

    private void exigirAtivo() {
        if (!isAtivo()) {
            throw new IllegalStateException("Agendamento não está ativo: " + status);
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
     * Retorna o cliente.
     *
     * @return cliente
     */
    public Cliente getCliente() {
        return cliente;
    }

    /**
     * Transfere o agendamento para outro cliente (vínculo à conta do cliente após prova de posse).
     *
     * @param novoCliente cliente que passa a ser o titular
     */
    public void transferirPara(Cliente novoCliente) {
        this.cliente = novoCliente;
    }

    /**
     * Retorna o profissional.
     *
     * @return profissional
     */
    public Profissional getProfissional() {
        return profissional;
    }

    /**
     * Retorna o serviço.
     *
     * @return serviço
     */
    public Servico getServico() {
        return servico;
    }

    /**
     * Retorna o início.
     *
     * @return início
     */
    public LocalDateTime getInicio() {
        return inicio;
    }

    /**
     * Retorna o fim.
     *
     * @return fim
     */
    public LocalDateTime getFim() {
        return fim;
    }

    /**
     * Retorna o status.
     *
     * @return status
     */
    public StatusAgendamento getStatus() {
        return status;
    }

    /**
     * Retorna o token público não adivinhável usado no link de autoatendimento.
     *
     * @return token público
     */
    public String getTokenPublico() {
        return tokenPublico;
    }
}

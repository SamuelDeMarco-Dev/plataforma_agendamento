package com.plataforma.agendamento.domain.notificacao;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Registro de uma notificação enviada; a unicidade (agendamento, tipo) evita reenvio duplicado.
 */
@Entity
@Table(name = "notificacao_whatsapp")
public class NotificacaoWhatsApp {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "agendamento_id", nullable = false)
    private Long agendamentoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoNotificacao tipo;

    @Column(name = "enviada_em", nullable = false)
    private LocalDateTime enviadaEm;

    /**
     * Construtor exigido pelo JPA.
     */
    protected NotificacaoWhatsApp() {
    }

    /**
     * Cria o registro de um envio.
     *
     * @param agendamentoId agendamento notificado
     * @param tipo tipo da notificação
     * @param enviadaEm momento do envio
     */
    public NotificacaoWhatsApp(Long agendamentoId, TipoNotificacao tipo, LocalDateTime enviadaEm) {
        this.agendamentoId = agendamentoId;
        this.tipo = tipo;
        this.enviadaEm = enviadaEm;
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
     * Agendamento notificado.
     *
     * @return id do agendamento
     */
    public Long getAgendamentoId() {
        return agendamentoId;
    }

    /**
     * Tipo da notificação.
     *
     * @return tipo
     */
    public TipoNotificacao getTipo() {
        return tipo;
    }

    /**
     * Momento do envio.
     *
     * @return data e hora
     */
    public LocalDateTime getEnviadaEm() {
        return enviadaEm;
    }
}

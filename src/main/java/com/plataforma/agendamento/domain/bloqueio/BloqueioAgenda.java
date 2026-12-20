package com.plataforma.agendamento.domain.bloqueio;

import com.plataforma.agendamento.domain.Profissional;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Período bloqueado na agenda para folgas, feriados ou férias.
 * Quando {@code profissional} é {@code null}, o bloqueio é geral e vale para todos os profissionais.
 */
@Entity
@Table(name = "bloqueio_agenda")
public class BloqueioAgenda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "profissional_id")
    private Profissional profissional;

    @Column(nullable = false)
    private LocalDateTime inicio;

    @Column(nullable = false)
    private LocalDateTime fim;

    @Column(nullable = false, length = 200)
    private String motivo;

    /**
     * Construtor exigido pelo JPA.
     */
    protected BloqueioAgenda() {
    }

    /**
     * Cria um bloqueio de agenda.
     *
     * @param profissional profissional afetado, ou {@code null} para bloqueio geral
     * @param inicio início do bloqueio
     * @param fim fim do bloqueio (posterior ao início)
     * @param motivo motivo do bloqueio (folga, feriado, férias etc.)
     * @throws IllegalArgumentException se o fim não for posterior ao início
     */
    public BloqueioAgenda(Profissional profissional, LocalDateTime inicio, LocalDateTime fim, String motivo) {
        validarIntervalo(inicio, fim);
        this.profissional = profissional;
        this.inicio = inicio;
        this.fim = fim;
        this.motivo = motivo;
    }

    /**
     * Atualiza os dados do bloqueio.
     *
     * @param profissional profissional afetado, ou {@code null} para bloqueio geral
     * @param inicio novo início
     * @param fim novo fim (posterior ao início)
     * @param motivo novo motivo
     * @throws IllegalArgumentException se o fim não for posterior ao início
     */
    public void atualizar(Profissional profissional, LocalDateTime inicio, LocalDateTime fim, String motivo) {
        validarIntervalo(inicio, fim);
        this.profissional = profissional;
        this.inicio = inicio;
        this.fim = fim;
        this.motivo = motivo;
    }

    /**
     * Indica se o bloqueio é geral (afeta todos os profissionais).
     *
     * @return {@code true} se não estiver restrito a um profissional
     */
    public boolean isGeral() {
        return profissional == null;
    }

    /**
     * Indica se este bloqueio impede um atendimento do profissional no intervalo informado.
     *
     * @param profissionalId identificador do profissional
     * @param outroInicio início do intervalo
     * @param outroFim fim do intervalo
     * @return {@code true} se o bloqueio se aplicar ao profissional e houver sobreposição
     */
    public boolean bloqueia(Long profissionalId, LocalDateTime outroInicio, LocalDateTime outroFim) {
        boolean aplica = profissional == null || profissional.getId().equals(profissionalId);
        return aplica && inicio.isBefore(outroFim) && outroInicio.isBefore(fim);
    }

    private static void validarIntervalo(LocalDateTime inicio, LocalDateTime fim) {
        if (inicio == null || fim == null || !inicio.isBefore(fim)) {
            throw new IllegalArgumentException("O fim do bloqueio deve ser posterior ao início");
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
     * Retorna o profissional bloqueado, ou {@code null} em bloqueios gerais.
     *
     * @return profissional ou {@code null}
     */
    public Profissional getProfissional() {
        return profissional;
    }

    /**
     * Retorna o início do bloqueio.
     *
     * @return início
     */
    public LocalDateTime getInicio() {
        return inicio;
    }

    /**
     * Retorna o fim do bloqueio.
     *
     * @return fim
     */
    public LocalDateTime getFim() {
        return fim;
    }

    /**
     * Retorna o motivo do bloqueio.
     *
     * @return motivo
     */
    public String getMotivo() {
        return motivo;
    }
}

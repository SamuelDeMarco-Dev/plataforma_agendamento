package com.plataforma.agendamento.domain;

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
import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Faixa semanal de atendimento de um profissional (dia da semana, início e fim).
 */
@Entity
@Table(name = "horario_atendimento")
public class HorarioAtendimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profissional_id", nullable = false)
    private Profissional profissional;

    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana", nullable = false, length = 10)
    private DayOfWeek diaSemana;

    @Column(nullable = false)
    private LocalTime inicio;

    @Column(nullable = false)
    private LocalTime fim;

    /**
     * Construtor exigido pelo JPA.
     */
    protected HorarioAtendimento() {
    }

    /**
     * Cria um horário de atendimento.
     *
     * @param profissional profissional dono do horário
     * @param diaSemana dia da semana
     * @param inicio hora de início
     * @param fim hora de fim (posterior ao início)
     * @throws IllegalArgumentException se o fim não for posterior ao início
     */
    public HorarioAtendimento(Profissional profissional, DayOfWeek diaSemana, LocalTime inicio, LocalTime fim) {
        if (!inicio.isBefore(fim)) {
            throw new IllegalArgumentException("O horário de fim deve ser posterior ao de início");
        }
        this.profissional = profissional;
        this.diaSemana = diaSemana;
        this.inicio = inicio;
        this.fim = fim;
    }

    /**
     * Indica se este horário se sobrepõe a outra faixa no mesmo dia.
     *
     * @param dia dia da semana
     * @param outroInicio início da outra faixa
     * @param outroFim fim da outra faixa
     * @return {@code true} se houver sobreposição
     */
    public boolean sobrepoe(DayOfWeek dia, LocalTime outroInicio, LocalTime outroFim) {
        return diaSemana == dia && inicio.isBefore(outroFim) && outroInicio.isBefore(fim);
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
     * Retorna o dia da semana.
     *
     * @return dia da semana
     */
    public DayOfWeek getDiaSemana() {
        return diaSemana;
    }

    /**
     * Retorna a hora de início.
     *
     * @return início
     */
    public LocalTime getInicio() {
        return inicio;
    }

    /**
     * Retorna a hora de fim.
     *
     * @return fim
     */
    public LocalTime getFim() {
        return fim;
    }
}

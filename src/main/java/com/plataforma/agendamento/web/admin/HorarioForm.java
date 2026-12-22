package com.plataforma.agendamento.web.admin;

import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Formulário MVC para inclusão de faixa de horário de atendimento.
 */
public class HorarioForm {

    @NotNull(message = "Selecione o dia da semana")
    private DayOfWeek diaSemana = DayOfWeek.MONDAY;

    private List<DayOfWeek> dias = new ArrayList<>();

    @NotNull(message = "Informe o horário de início")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime inicio;

    @NotNull(message = "Informe o horário de término")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime fim;

    /**
     * Cria um formulário vazio.
     */
    public HorarioForm() {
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
     * Define o dia da semana.
     *
     * @param diaSemana dia da semana
     */
    public void setDiaSemana(DayOfWeek diaSemana) {
        this.diaSemana = diaSemana;
    }

    /**
     * Retorna os dias marcados para receber a mesma faixa.
     *
     * @return dias da semana
     */
    public List<DayOfWeek> getDias() {
        return dias;
    }

    /**
     * Define os dias marcados.
     *
     * @param dias dias da semana
     */
    public void setDias(List<DayOfWeek> dias) {
        this.dias = dias == null ? new ArrayList<>() : dias;
    }

    /**
     * Retorna o horário de início.
     *
     * @return início
     */
    public LocalTime getInicio() {
        return inicio;
    }

    /**
     * Define o horário de início.
     *
     * @param inicio início
     */
    public void setInicio(LocalTime inicio) {
        this.inicio = inicio;
    }

    /**
     * Retorna o horário de fim.
     *
     * @return fim
     */
    public LocalTime getFim() {
        return fim;
    }

    /**
     * Define o horário de fim.
     *
     * @param fim fim
     */
    public void setFim(LocalTime fim) {
        this.fim = fim;
    }
}

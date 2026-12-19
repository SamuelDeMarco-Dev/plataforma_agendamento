package com.plataforma.agendamento.web.dto;

import jakarta.validation.constraints.NotNull;
import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Dados de entrada para cadastrar um horário de atendimento.
 *
 * @param diaSemana dia da semana (ex.: {@code MONDAY})
 * @param inicio hora de início ({@code HH:mm})
 * @param fim hora de fim ({@code HH:mm})
 */
public record HorarioRequest(@NotNull DayOfWeek diaSemana, @NotNull LocalTime inicio, @NotNull LocalTime fim) {
}

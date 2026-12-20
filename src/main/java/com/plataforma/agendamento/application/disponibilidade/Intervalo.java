package com.plataforma.agendamento.application.disponibilidade;

import java.time.LocalDateTime;

/**
 * Intervalo de tempo semiaberto {@code [inicio, fim)} que ocupa a agenda.
 *
 * @param inicio início
 * @param fim fim
 */
public record Intervalo(LocalDateTime inicio, LocalDateTime fim) {

    /**
     * Indica se este intervalo se sobrepõe a outro (extremidades que apenas se tocam não sobrepõem).
     *
     * @param outroInicio início do outro intervalo
     * @param outroFim fim do outro intervalo
     * @return {@code true} se houver sobreposição
     */
    public boolean sobrepoe(LocalDateTime outroInicio, LocalDateTime outroFim) {
        return inicio.isBefore(outroFim) && outroInicio.isBefore(fim);
    }
}

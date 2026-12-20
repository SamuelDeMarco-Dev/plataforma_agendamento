package com.plataforma.agendamento.application.disponibilidade;

import java.time.LocalDateTime;

/**
 * Slot livre para agendamento.
 *
 * @param inicio início do slot
 * @param fim fim do slot
 * @param profissionalId profissional que atende no slot
 * @param profissionalNome nome do profissional
 */
public record HorarioDisponivel(LocalDateTime inicio, LocalDateTime fim, Long profissionalId,
        String profissionalNome) {
}

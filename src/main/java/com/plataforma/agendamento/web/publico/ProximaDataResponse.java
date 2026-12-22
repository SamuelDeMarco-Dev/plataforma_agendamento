package com.plataforma.agendamento.web.publico;

import java.time.LocalDate;

/**
 * Próximo dia com horário livre.
 *
 * @param data o dia
 */
public record ProximaDataResponse(LocalDate data) {
}

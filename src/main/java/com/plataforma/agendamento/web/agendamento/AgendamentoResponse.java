package com.plataforma.agendamento.web.agendamento;

import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import java.time.LocalDateTime;

/**
 * Representação de um agendamento na API.
 *
 * @param id id
 * @param clienteId cliente
 * @param profissionalId profissional
 * @param servicoId serviço
 * @param inicio início
 * @param fim fim calculado pela duração do serviço
 * @param status status
 */
public record AgendamentoResponse(Long id, Long clienteId, Long profissionalId, Long servicoId,
        LocalDateTime inicio, LocalDateTime fim, StatusAgendamento status) {

    /**
     * Converte a entidade.
     *
     * @param a agendamento
     * @return resposta
     */
    public static AgendamentoResponse de(Agendamento a) {
        return new AgendamentoResponse(a.getId(), a.getCliente().getId(), a.getProfissional().getId(),
                a.getServico().getId(), a.getInicio(), a.getFim(), a.getStatus());
    }
}

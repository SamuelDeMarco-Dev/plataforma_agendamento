package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import java.time.LocalDateTime;

/**
 * Resposta da criação pública de agendamento (sem expor dados privados do cadastro interno).
 *
 * @param id identificador do agendamento
 * @param tokenPublico token público não adivinhável para o link {@code /agendamento/{token}}
 * @param clienteNome nome da cliente
 * @param whatsapp WhatsApp da cliente no formato E.164 BR
 * @param servicoId identificador do serviço
 * @param servicoNome nome do serviço
 * @param profissionalId identificador do profissional
 * @param profissionalNome nome do profissional
 * @param inicio data e hora de início
 * @param fim data e hora de término calculada pela duração do serviço
 * @param status status do agendamento
 */
public record AgendamentoPublicoResponse(
        Long id,
        String tokenPublico,
        String clienteNome,
        String whatsapp,
        Long servicoId,
        String servicoNome,
        Long profissionalId,
        String profissionalNome,
        LocalDateTime inicio,
        LocalDateTime fim,
        StatusAgendamento status) {

    /**
     * Converte a entidade em resposta pública.
     *
     * @param agendamento agendamento persistido
     * @return resposta pública
     */
    public static AgendamentoPublicoResponse de(Agendamento agendamento) {
        return new AgendamentoPublicoResponse(
                agendamento.getId(),
                agendamento.getTokenPublico(),
                agendamento.getCliente().getNome(),
                agendamento.getCliente().getTelefone(),
                agendamento.getServico().getId(),
                agendamento.getServico().getNome(),
                agendamento.getProfissional().getId(),
                agendamento.getProfissional().getNome(),
                agendamento.getInicio(),
                agendamento.getFim(),
                agendamento.getStatus());
    }
}

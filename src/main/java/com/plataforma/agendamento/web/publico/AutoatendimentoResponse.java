package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.agendamento.AutoatendimentoService.StatusAlteracao;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import java.time.LocalDateTime;

/**
 * Resumo público de um agendamento consultado por token na página {@code /agendamento/{token}}
 * (sem expor e-mails ou identificadores internos do cadastro).
 *
 * @param tokenPublico token público de autoatendimento
 * @param clienteNome nome da cliente
 * @param servicoNome nome do serviço
 * @param servicoDuracaoFormatada duração formatada (ex.: {@code 1h})
 * @param servicoPrecoFormatado preço formatado em reais
 * @param profissionalNome nome do profissional
 * @param inicio data e hora de início
 * @param fim data e hora de término
 * @param status status do agendamento
 * @param podeAlterar indica se cancelar/remarcar está permitido neste instante
 * @param motivoBloqueio motivo amigável quando {@code podeAlterar} é {@code false}
 * @param antecedenciaMinimaHoras antecedência mínima configurada no estabelecimento (horas)
 */
public record AutoatendimentoResponse(
        String tokenPublico,
        String clienteNome,
        String servicoNome,
        String servicoDuracaoFormatada,
        String servicoPrecoFormatado,
        String profissionalNome,
        LocalDateTime inicio,
        LocalDateTime fim,
        StatusAgendamento status,
        boolean podeAlterar,
        String motivoBloqueio,
        int antecedenciaMinimaHoras) {

    /**
     * Constrói a resposta pública a partir do agendamento e da avaliação de alteração.
     *
     * @param agendamento agendamento persistido
     * @param alteracao avaliação da permissão de cancelar/remarcar
     * @return resposta pública de autoatendimento
     */
    public static AutoatendimentoResponse de(Agendamento agendamento, StatusAlteracao alteracao) {
        return new AutoatendimentoResponse(
                agendamento.getTokenPublico(),
                agendamento.getCliente().getNome(),
                agendamento.getServico().getNome(),
                ServicoPublicoView.formatarDuracao(agendamento.getServico().getDuracaoMinutos()),
                ServicoPublicoView.formatarPreco(agendamento.getServico().getPreco()),
                agendamento.getProfissional().getNome(),
                agendamento.getInicio(),
                agendamento.getFim(),
                agendamento.getStatus(),
                alteracao.podeAlterar(),
                alteracao.motivoBloqueio(),
                alteracao.antecedenciaMinimaHoras());
    }
}

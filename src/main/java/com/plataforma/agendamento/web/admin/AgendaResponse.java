package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.agendamento.AgendaService.AgendaPeriodo;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.web.dto.HorarioResponse;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Resposta JSON da visão de agenda do painel. Datas e horas seguem {@code yyyy-MM-dd'T'HH:mm} e
 * {@code HH:mm}; o dia da semana é numérico (1 = segunda … 7 = domingo).
 *
 * @param agora data e hora atuais do servidor
 * @param profissionais profissionais com o expediente semanal
 * @param agendamentos agendamentos do período
 * @param bloqueios bloqueios do período
 */
public record AgendaResponse(String agora, List<ProfissionalItem> profissionais, List<AgendamentoItem> agendamentos,
        List<BloqueioItem> bloqueios) {

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * Profissional com expediente.
     *
     * @param id identificador
     * @param nome nome
     * @param ativo se aceita novos agendamentos
     * @param expediente faixas semanais de atendimento
     */
    public record ProfissionalItem(Long id, String nome, boolean ativo, List<FaixaItem> expediente) {
    }

    /**
     * Faixa de expediente.
     *
     * @param diaSemana 1 (segunda) a 7 (domingo)
     * @param inicio hora inicial
     * @param fim hora final
     */
    public record FaixaItem(int diaSemana, String inicio, String fim) {
    }

    /**
     * Agendamento no calendário.
     *
     * @param id identificador
     * @param profissionalId profissional
     * @param cliente nome do cliente
     * @param telefone telefone do cliente
     * @param servico nome do serviço
     * @param inicio início
     * @param fim fim
     * @param status status (nome do enum)
     * @param statusRotulo rótulo do status em português
     * @param ativo se ainda aceita ações (agendado)
     * @param waConfirmar link do WhatsApp com a confirmação, ou {@code null}
     * @param waLembrar link do WhatsApp com o lembrete, ou {@code null}
     */
    public record AgendamentoItem(Long id, Long profissionalId, String cliente, String telefone, String servico,
            String inicio, String fim, String status, String statusRotulo, boolean ativo, String waConfirmar,
            String waLembrar) {
    }

    /**
     * Bloqueio de agenda.
     *
     * @param profissionalId profissional, ou {@code null} se vale para todos
     * @param inicio início
     * @param fim fim
     * @param motivo motivo
     */
    public record BloqueioItem(Long profissionalId, String inicio, String fim, String motivo) {
    }

    /**
     * Monta a resposta a partir dos dados do período.
     *
     * @param periodo dados consultados
     * @param agora instante atual
     * @param fmt formatador administrativo (rótulos e links do WhatsApp)
     * @param estabelecimento configurações usadas nas mensagens do WhatsApp
     * @return resposta serializável
     */
    public static AgendaResponse de(AgendaPeriodo periodo, LocalDateTime agora, AdminFormatador fmt,
            Estabelecimento estabelecimento) {
        List<ProfissionalItem> profs = periodo.profissionais().stream()
                .map(p -> profissional(p, periodo.expediente().getOrDefault(p.id(), List.of())))
                .toList();
        List<AgendamentoItem> ags = periodo.agendamentos().stream()
                .map(a -> agendamento(a, fmt, estabelecimento))
                .toList();
        List<BloqueioItem> blqs = periodo.bloqueios().stream().map(AgendaResponse::bloqueio).toList();
        return new AgendaResponse(DATA_HORA.format(agora), profs, ags, blqs);
    }

    private static ProfissionalItem profissional(ProfissionalResponse p, List<HorarioResponse> horarios) {
        List<FaixaItem> faixas = horarios.stream()
                .map(h -> new FaixaItem(h.diaSemana().getValue(), HORA.format(h.inicio()), HORA.format(h.fim())))
                .toList();
        return new ProfissionalItem(p.id(), p.nome(), p.ativo(), faixas);
    }

    private static AgendamentoItem agendamento(Agendamento a, AdminFormatador fmt, Estabelecimento est) {
        boolean ativo = a.isAtivo();
        return new AgendamentoItem(a.getId(), a.getProfissional().getId(), a.getCliente().getNome(),
                a.getCliente().getTelefone(), a.getServico().getNome(), DATA_HORA.format(a.getInicio()),
                DATA_HORA.format(a.getFim()), a.getStatus().name(), fmt.status(a.getStatus()), ativo,
                ativo ? fmt.linkNotificacao(a, est, "CONFIRMACAO") : null,
                ativo ? fmt.linkNotificacao(a, est, "LEMBRETE") : null);
    }

    private static BloqueioItem bloqueio(BloqueioAgenda b) {
        return new BloqueioItem(b.getProfissional() == null ? null : b.getProfissional().getId(),
                DATA_HORA.format(b.getInicio()), DATA_HORA.format(b.getFim()), b.getMotivo());
    }
}

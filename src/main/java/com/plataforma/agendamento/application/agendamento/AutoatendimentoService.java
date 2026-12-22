package com.plataforma.agendamento.application.agendamento;

import com.plataforma.agendamento.application.disponibilidade.DisponibilidadeService;
import com.plataforma.agendamento.application.disponibilidade.HorarioDisponivel;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de autoatendimento do cliente via token público ({@code /agendamento/{token}}):
 * consulta de resumo, horários livres para remarcação, remarcação e cancelamento respeitando
 * a antecedência mínima configurada no estabelecimento.
 */
@Service
@Transactional
public class AutoatendimentoService {

    private static final String MSG_NAO_ENCONTRADO = "Agendamento não encontrado";

    private final AgendamentoRepository agendamentos;
    private final AgendamentoService agendamentoService;
    private final DisponibilidadeService disponibilidadeService;
    private final EstabelecimentoService estabelecimentoService;
    private final Clock clock;

    /**
     * Cria o serviço de autoatendimento.
     *
     * @param agendamentos repositório de agendamentos
     * @param agendamentoService casos de uso de agendamento (reaproveita regras na remarcação)
     * @param disponibilidadeService consulta de horários disponíveis
     * @param estabelecimentoService configurações do estabelecimento (antecedência mínima)
     * @param clock relógio no fuso do estabelecimento
     */
    public AutoatendimentoService(AgendamentoRepository agendamentos,
            AgendamentoService agendamentoService,
            DisponibilidadeService disponibilidadeService,
            EstabelecimentoService estabelecimentoService,
            Clock clock) {
        this.agendamentos = agendamentos;
        this.agendamentoService = agendamentoService;
        this.disponibilidadeService = disponibilidadeService;
        this.estabelecimentoService = estabelecimentoService;
        this.clock = clock;
    }

    /**
     * Busca um agendamento pelo token público, sem expor o valor procurado em caso de erro.
     *
     * @param token token público da URL
     * @return agendamento correspondente
     * @throws AgendamentoNaoEncontradoException se o token for vazio ou inexistente
     */
    @Transactional(readOnly = true)
    public Agendamento buscarPorToken(String token) {
        if (token == null || token.isBlank()) {
            throw new AgendamentoNaoEncontradoException(MSG_NAO_ENCONTRADO);
        }
        return agendamentos.findByTokenPublico(token.trim())
                .orElseThrow(() -> new AgendamentoNaoEncontradoException(MSG_NAO_ENCONTRADO));
    }

    /**
     * Avalia se o cliente pode cancelar ou remarcar o agendamento neste instante.
     *
     * @param agendamento agendamento avaliado
     * @return status com permissão, eventual motivo do bloqueio e antecedência configurada
     */
    @Transactional(readOnly = true)
    public StatusAlteracao avaliarAlteracao(Agendamento agendamento) {
        int antecedenciaHoras = estabelecimentoService.obter().getAntecedenciaMinimaHoras();
        if (!agendamento.isAtivo()) {
            return new StatusAlteracao(false, motivoStatusInativo(agendamento.getStatus()), antecedenciaHoras);
        }
        LocalDateTime agora = LocalDateTime.now(clock);
        if (!agendamento.getInicio().isAfter(agora)) {
            return new StatusAlteracao(false,
                    "Não é possível alterar um agendamento que já começou ou passou.", antecedenciaHoras);
        }
        if (antecedenciaHoras > 0) {
            LocalDateTime limite = agendamento.getInicio().minusHours(antecedenciaHoras);
            if (agora.isAfter(limite)) {
                return new StatusAlteracao(false, mensagemAntecedencia(antecedenciaHoras), antecedenciaHoras);
            }
        }
        return new StatusAlteracao(true, null, antecedenciaHoras);
    }

    /**
     * Lista os horários livres para remarcar o agendamento em uma data, desconsiderando o próprio
     * horário ocupado pelo agendamento e excluindo o início exatamente igual ao atual.
     *
     * @param token token público do agendamento
     * @param data dia consultado
     * @return horários livres para remarcação
     */
    @Transactional(readOnly = true)
    public List<HorarioDisponivel> listarHorariosParaRemarcacao(String token, LocalDate data) {
        Agendamento agendamento = buscarPorToken(token);
        exigirAlteravel(agendamento, "remarcar");
        return horariosLivresDiferentesDoAtual(agendamento, data);
    }

    /**
     * Encontra a próxima data com ao menos um horário disponível para remarcar o agendamento.
     *
     * @param token token público do agendamento
     * @param aPartirDe primeiro dia pesquisado (inclusive)
     * @param dias quantidade máxima de dias pesquisados
     * @return próxima data com vaga, se existir
     */
    @Transactional(readOnly = true)
    public Optional<LocalDate> proximaDataParaRemarcacao(String token, LocalDate aPartirDe, int dias) {
        Agendamento agendamento = buscarPorToken(token);
        exigirAlteravel(agendamento, "remarcar");
        for (int i = 0; i < dias; i++) {
            LocalDate dia = aPartirDe.plusDays(i);
            if (!horariosLivresDiferentesDoAtual(agendamento, dia).isEmpty()) {
                return Optional.of(dia);
            }
        }
        return Optional.empty();
    }

    /**
     * Cancela o agendamento pelo link de autoatendimento, respeitando status e antecedência mínima.
     *
     * @param token token público do agendamento
     * @return agendamento cancelado
     */
    public Agendamento cancelarPorToken(String token) {
        Agendamento agendamento = buscarPorToken(token);
        exigirAlteravel(agendamento, "cancelar");
        agendamento.cancelar();
        return agendamento;
    }

    /**
     * Remarca o agendamento pelo link de autoatendimento, respeitando status, antecedência mínima
     * e todas as regras de agendamento (passado, horário de atendimento, conflitos e bloqueios).
     *
     * @param token token público do agendamento
     * @param novoInicio nova data e hora de início
     * @return agendamento remarcado
     */
    public Agendamento remarcarPorToken(String token, LocalDateTime novoInicio) {
        Agendamento agendamento = buscarPorToken(token);
        exigirAlteravel(agendamento, "remarcar");
        if (agendamento.getInicio().equals(novoInicio)) {
            throw new RegraAgendamentoException("Escolha um horário diferente do agendamento atual");
        }
        return agendamentoService.remarcar(agendamento.getId(), novoInicio);
    }

    private List<HorarioDisponivel> horariosLivresDiferentesDoAtual(Agendamento agendamento, LocalDate data) {
        return disponibilidadeService.listar(
                        agendamento.getServico().getId(),
                        agendamento.getProfissional().getId(),
                        data,
                        agendamento.getId())
                .stream()
                .filter(h -> !h.inicio().equals(agendamento.getInicio()))
                .toList();
    }

    private void exigirAlteravel(Agendamento agendamento, String operacao) {
        if (!agendamento.isAtivo()) {
            throw new TransicaoStatusInvalidaException(operacao, agendamento.getStatus());
        }
        LocalDateTime agora = LocalDateTime.now(clock);
        if (!agendamento.getInicio().isAfter(agora)) {
            throw new RegraAgendamentoException(
                    "Não é possível " + operacao + " um agendamento que já começou ou passou");
        }
        int antecedenciaHoras = estabelecimentoService.obter().getAntecedenciaMinimaHoras();
        if (antecedenciaHoras > 0) {
            LocalDateTime limite = agendamento.getInicio().minusHours(antecedenciaHoras);
            if (agora.isAfter(limite)) {
                throw new RegraAgendamentoException(mensagemAntecedencia(antecedenciaHoras));
            }
        }
    }

    private static String mensagemAntecedencia(int horas) {
        String unidade = horas == 1 ? "hora" : "horas";
        return "Cancelamento e remarcação exigem antecedência mínima de " + horas + " " + unidade + ".";
    }

    private static String motivoStatusInativo(StatusAgendamento status) {
        return switch (status) {
            case CANCELADO -> "Este agendamento já foi cancelado.";
            case CONCLUIDO -> "Este agendamento já foi concluído.";
            case NAO_COMPARECEU -> "Este agendamento foi marcado como não comparecimento.";
            default -> "Este agendamento não pode mais ser alterado.";
        };
    }

    /**
     * Resultado da avaliação de permissão de alteração no autoatendimento.
     *
     * @param podeAlterar {@code true} se o cliente pode cancelar ou remarcar agora
     * @param motivoBloqueio explicação amigável quando {@code podeAlterar} é {@code false}
     * @param antecedenciaMinimaHoras antecedência mínima configurada no estabelecimento
     */
    public record StatusAlteracao(boolean podeAlterar, String motivoBloqueio, int antecedenciaMinimaHoras) {
    }
}

package com.plataforma.agendamento.application.disponibilidade;

import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.infrastructure.HorarioAtendimentoRepository;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.bloqueio.BloqueioAgendaRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Consulta de horários livres a partir dos horários de atendimento, duração do serviço, agendamentos ativos
 * e bloqueios de agenda.
 */
@Service
@Transactional(readOnly = true)
public class DisponibilidadeService {

    private final ServicoService servicos;
    private final ProfissionalRepository profissionais;
    private final HorarioAtendimentoRepository horarios;
    private final AgendamentoRepository agendamentos;
    private final BloqueioAgendaRepository bloqueios;
    private final Clock clock;
    private final Duration passo;

    /**
     * Cria o serviço.
     *
     * @param servicos casos de uso de serviços
     * @param profissionais repositório de profissionais
     * @param horarios repositório de horários de atendimento
     * @param agendamentos repositório de agendamentos
     * @param bloqueios repositório de bloqueios
     * @param clock relógio
     * @param passoMinutos intervalo entre inícios candidatos, em minutos
     */
    public DisponibilidadeService(ServicoService servicos, ProfissionalRepository profissionais,
            HorarioAtendimentoRepository horarios, AgendamentoRepository agendamentos,
            BloqueioAgendaRepository bloqueios, Clock clock,
            @Value("${app.agendamento.passo-minutos:30}") long passoMinutos) {
        this.servicos = servicos;
        this.profissionais = profissionais;
        this.horarios = horarios;
        this.agendamentos = agendamentos;
        this.bloqueios = bloqueios;
        this.clock = clock;
        this.passo = Duration.ofMinutes(passoMinutos);
    }

    /**
     * Lista os slots livres de um serviço em uma data.
     *
     * @param servicoId serviço desejado
     * @param profissionalId profissional; {@code null} agrega todos os ativos que atendem o serviço
     * @param data dia consultado
     * @return slots livres ordenados por início e profissional
     * @throws com.plataforma.agendamento.application.ServicoNaoEncontradoException se o serviço não existir
     * @throws ResponseStatusException 404 se o profissional não existir
     * @throws RegraAgendamentoException se o serviço ou profissional estiver inativo ou não o atender
     */
    public List<HorarioDisponivel> listar(Long servicoId, Long profissionalId, LocalDate data) {
        return listar(servicoId, profissionalId, data, null);
    }

    /**
     * Lista os slots livres de um serviço em uma data, opcionalmente desconsiderando um agendamento
     * existente (usado na remarcação para liberar o intervalo atual do próprio agendamento).
     *
     * @param servicoId serviço desejado
     * @param profissionalId profissional; {@code null} agrega todos os ativos que atendem o serviço
     * @param data dia consultado
     * @param ignorarAgendamentoId identificador de agendamento a desconsiderar nos ocupados (opcional)
     * @return slots livres ordenados por início e profissional
     * @throws com.plataforma.agendamento.application.ServicoNaoEncontradoException se o serviço não existir
     * @throws ResponseStatusException 404 se o profissional não existir
     * @throws RegraAgendamentoException se o serviço ou profissional estiver inativo ou não o atender
     */
    public List<HorarioDisponivel> listar(Long servicoId, Long profissionalId, LocalDate data,
            Long ignorarAgendamentoId) {
        Servico servico = servicos.buscar(servicoId);
        if (!servico.isAtivo()) {
            throw new RegraAgendamentoException("Serviço inativo");
        }
        List<Profissional> candidatos = candidatos(servicoId, profissionalId);
        Duration duracao = Duration.ofMinutes(servico.getDuracaoMinutos());
        LocalDateTime agora = LocalDateTime.now(clock);
        List<HorarioDisponivel> resultado = new ArrayList<>();
        for (Profissional p : candidatos) {
            for (LocalDateTime inicio : CalculadoraHorarios.calcular(data, faixas(p, data), duracao, passo,
                    ocupados(p, data, ignorarAgendamentoId), agora)) {
                resultado.add(new HorarioDisponivel(inicio, inicio.plus(duracao), p.getId(), p.getNome()));
            }
        }
        resultado.sort(Comparator.comparing(HorarioDisponivel::inicio)
                .thenComparing(HorarioDisponivel::profissionalId));
        return resultado;
    }

    /**
     * Procura o primeiro dia, a partir de {@code aPartirDe}, com ao menos um horário livre.
     *
     * @param servicoId serviço desejado
     * @param profissionalId profissional; {@code null} considera todos os que atendem o serviço
     * @param aPartirDe primeiro dia pesquisado (inclusive)
     * @param dias quantidade de dias pesquisados
     * @return o primeiro dia com vaga, se houver dentro da janela
     */
    public Optional<LocalDate> proximaDataComVaga(Long servicoId, Long profissionalId, LocalDate aPartirDe,
            int dias) {
        return proximaDataComVaga(servicoId, profissionalId, aPartirDe, dias, null);
    }

    /**
     * Procura o primeiro dia, a partir de {@code aPartirDe}, com ao menos um horário livre,
     * opcionalmente desconsiderando o intervalo de um agendamento existente.
     *
     * @param servicoId serviço desejado
     * @param profissionalId profissional; {@code null} considera todos os que atendem o serviço
     * @param aPartirDe primeiro dia pesquisado (inclusive)
     * @param dias quantidade de dias pesquisados
     * @param ignorarAgendamentoId identificador de agendamento a desconsiderar nos ocupados (opcional)
     * @return o primeiro dia com vaga, se houver dentro da janela
     */
    public Optional<LocalDate> proximaDataComVaga(Long servicoId, Long profissionalId, LocalDate aPartirDe,
            int dias, Long ignorarAgendamentoId) {
        for (int i = 0; i < dias; i++) {
            LocalDate dia = aPartirDe.plusDays(i);
            if (!listar(servicoId, profissionalId, dia, ignorarAgendamentoId).isEmpty()) {
                return Optional.of(dia);
            }
        }
        return Optional.empty();
    }

    private List<Profissional> candidatos(Long servicoId, Long profissionalId) {
        if (profissionalId == null) {
            return profissionais.findAll().stream()
                    .filter(p -> p.isAtivo() && p.getServicoIds().contains(servicoId)).toList();
        }
        Profissional p = profissionais.findById(profissionalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profissional não encontrado"));
        if (!p.isAtivo()) {
            throw new RegraAgendamentoException("Profissional inativo");
        }
        if (!p.getServicoIds().contains(servicoId)) {
            throw new RegraAgendamentoException("Profissional não atende o serviço");
        }
        return List.of(p);
    }

    private List<Intervalo> faixas(Profissional p, LocalDate data) {
        return horarios.findByProfissionalIdOrderByDiaSemanaAscInicioAsc(p.getId()).stream()
                .filter(h -> h.getDiaSemana() == data.getDayOfWeek())
                .map(h -> new Intervalo(data.atTime(h.getInicio()), data.atTime(h.getFim()))).toList();
    }

    private List<Intervalo> ocupados(Profissional p, LocalDate data, Long ignorarAgendamentoId) {
        LocalDateTime de = data.atStartOfDay();
        LocalDateTime ate = data.plusDays(1).atStartOfDay();
        List<Intervalo> ocupados = new ArrayList<>();
        agendamentos.findAtivosNoPeriodo(p.getId(), StatusAgendamento.AGENDADO, de, ate).stream()
                .filter(a -> ignorarAgendamentoId == null || !ignorarAgendamentoId.equals(a.getId()))
                .forEach(a -> ocupados.add(new Intervalo(a.getInicio(), a.getFim())));
        bloqueios.findAplicaveisNoPeriodo(p.getId(), de, ate)
                .forEach(b -> ocupados.add(new Intervalo(b.getInicio(), b.getFim())));
        return ocupados;
    }
}

package com.plataforma.agendamento.application.agendamento;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.bloqueio.BloqueioAgendaRepository;
import com.plataforma.agendamento.web.dto.HorarioResponse;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Reúne os dados da visão de agenda (dia/semana) do painel: agendamentos, bloqueios e
 * expediente dos profissionais em um intervalo de datas.
 */
@Service
@Transactional(readOnly = true)
public class AgendaService {

    /** Quantidade máxima de dias aceita em uma consulta de agenda. */
    public static final int MAXIMO_DIAS = 31;

    private final AgendamentoRepository agendamentos;
    private final BloqueioAgendaRepository bloqueios;
    private final ProfissionalService profissionais;

    /**
     * Cria o serviço.
     *
     * @param agendamentos repositório de agendamentos
     * @param bloqueios repositório de bloqueios de agenda
     * @param profissionais serviço de profissionais (cadastro e expediente)
     */
    public AgendaService(AgendamentoRepository agendamentos, BloqueioAgendaRepository bloqueios,
            ProfissionalService profissionais) {
        this.agendamentos = agendamentos;
        this.bloqueios = bloqueios;
        this.profissionais = profissionais;
    }

    /**
     * Consulta a agenda de um intervalo de dias.
     *
     * @param inicio primeiro dia (inclusivo)
     * @param fim último dia (inclusivo)
     * @param profissionalId filtro opcional de profissional
     * @return dados do período
     * @throws ResponseStatusException 400 se o intervalo for inválido ou maior que {@value #MAXIMO_DIAS} dias
     */
    public AgendaPeriodo consultar(LocalDate inicio, LocalDate fim, Long profissionalId) {
        if (inicio == null || fim == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe 'inicio' e 'fim' (yyyy-MM-dd)");
        }
        if (fim.isBefore(inicio)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'inicio' deve ser anterior ou igual a 'fim'");
        }
        if (ChronoUnit.DAYS.between(inicio, fim) + 1 > MAXIMO_DIAS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O intervalo deve ter no máximo " + MAXIMO_DIAS + " dias");
        }
        var de = inicio.atStartOfDay();
        var ate = fim.plusDays(1).atStartOfDay();
        List<ProfissionalResponse> lista = profissionais.listar().stream()
                .filter(p -> profissionalId == null || profissionalId.equals(p.id()))
                .toList();
        Map<Long, List<HorarioResponse>> expediente = new LinkedHashMap<>();
        for (ProfissionalResponse p : lista) {
            expediente.put(p.id(), profissionais.listarHorarios(p.id()));
        }
        List<Agendamento> ags = agendamentos.findNoPeriodo(de, ate, profissionalId);
        List<BloqueioAgenda> blqs = bloqueios.findNoPeriodo(de, ate, profissionalId);
        return new AgendaPeriodo(lista, expediente, ags, blqs);
    }

    /**
     * Dados de um período da agenda.
     *
     * @param profissionais profissionais considerados
     * @param expediente expediente semanal por id de profissional
     * @param agendamentos agendamentos que começam no período
     * @param bloqueios bloqueios que se sobrepõem ao período
     */
    public record AgendaPeriodo(List<ProfissionalResponse> profissionais, Map<Long, List<HorarioResponse>> expediente,
            List<Agendamento> agendamentos, List<BloqueioAgenda> bloqueios) {
    }
}

package com.plataforma.agendamento.application.cliente;

import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lista os agendamentos do cliente logado ("Meus agendamentos"), separando próximos e anteriores.
 */
@Service
@Transactional(readOnly = true)
public class MeusAgendamentosService {

    private final AgendamentoRepository agendamentos;
    private final Clock clock;

    /**
     * Cria o serviço.
     *
     * @param agendamentos repositório de agendamentos
     * @param clock relógio no fuso do estabelecimento
     */
    public MeusAgendamentosService(AgendamentoRepository agendamentos, Clock clock) {
        this.agendamentos = agendamentos;
        this.clock = clock;
    }

    /**
     * Agendamentos do cliente divididos entre próximos e anteriores.
     *
     * @param proximos ativos que ainda não começaram, do mais próximo para o mais distante
     * @param anteriores demais agendamentos (passados, concluídos ou cancelados), do mais recente para o mais antigo
     */
    public record Resultado(List<Agendamento> proximos, List<Agendamento> anteriores) {
    }

    /**
     * Lista os agendamentos do cliente.
     *
     * @param clienteId id do cliente
     * @return próximos e anteriores
     */
    public Resultado listar(Long clienteId) {
        LocalDateTime agora = LocalDateTime.now(clock);
        List<Agendamento> todos = agendamentos.findByClienteIdOrderByInicioDesc(clienteId);
        List<Agendamento> proximos = todos.stream()
                .filter(a -> a.isAtivo() && a.getInicio().isAfter(agora))
                .sorted(Comparator.comparing(Agendamento::getInicio))
                .toList();
        List<Agendamento> anteriores = todos.stream().filter(a -> !proximos.contains(a)).toList();
        return new Resultado(proximos, anteriores);
    }
}

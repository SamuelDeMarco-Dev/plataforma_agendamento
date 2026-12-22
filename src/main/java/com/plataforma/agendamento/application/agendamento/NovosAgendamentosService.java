package com.plataforma.agendamento.application.agendamento;

import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consulta novos agendamentos criados desde a última visita registrada do administrador,
 * usando o identificador crescente de {@link Agendamento} como marca d'água.
 */
@Service
@Transactional(readOnly = true)
public class NovosAgendamentosService {

    private final AgendamentoRepository agendamentos;

    /**
     * Cria o serviço.
     *
     * @param agendamentos repositório de agendamentos
     */
    public NovosAgendamentosService(AgendamentoRepository agendamentos) {
        this.agendamentos = agendamentos;
    }

    /**
     * Conta quantos agendamentos foram criados após o último identificador visto.
     *
     * @param ultimoIdVisto último identificador visto na visita anterior (ou {@code 0})
     * @return quantidade de novos agendamentos
     */
    public long contarNovos(long ultimoIdVisto) {
        long maxId = agendamentos.findMaxId();
        long referencia = normalizarReferencia(ultimoIdVisto, maxId);
        if (maxId == 0L || referencia >= maxId) {
            return 0L;
        }
        return agendamentos.countByIdGreaterThan(referencia);
    }

    /**
     * Lista até os 20 agendamentos mais recentes criados após o último identificador visto.
     *
     * @param ultimoIdVisto último identificador visto na visita anterior (ou {@code 0})
     * @return novos agendamentos ordenados do mais recente para o mais antigo
     */
    public List<Agendamento> listarNovos(long ultimoIdVisto) {
        long maxId = agendamentos.findMaxId();
        long referencia = normalizarReferencia(ultimoIdVisto, maxId);
        if (maxId == 0L || referencia >= maxId) {
            return List.of();
        }
        return agendamentos.findTop20ByIdGreaterThanOrderByIdDesc(referencia);
    }

    /**
     * Retorna o maior identificador de agendamento existente no banco ({@code 0} se vazio).
     *
     * @return maior identificador atual
     */
    public long obterMaiorId() {
        return agendamentos.findMaxId();
    }

    private static long normalizarReferencia(long ultimoIdVisto, long maxId) {
        if (ultimoIdVisto < 0L || ultimoIdVisto > maxId) {
            return 0L;
        }
        return ultimoIdVisto;
    }
}

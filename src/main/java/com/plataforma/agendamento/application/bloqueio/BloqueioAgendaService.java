package com.plataforma.agendamento.application.bloqueio;

import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.bloqueio.BloqueioAgendaRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Casos de uso do CRUD de bloqueios de agenda (folgas, feriados e férias).
 */
@Service
@Transactional
public class BloqueioAgendaService {

    private final BloqueioAgendaRepository bloqueios;
    private final ProfissionalRepository profissionais;

    /**
     * Cria o serviço.
     *
     * @param bloqueios repositório de bloqueios
     * @param profissionais repositório de profissionais
     */
    public BloqueioAgendaService(BloqueioAgendaRepository bloqueios, ProfissionalRepository profissionais) {
        this.bloqueios = bloqueios;
        this.profissionais = profissionais;
    }

    /**
     * Lista os bloqueios ordenados por início.
     *
     * @return bloqueios cadastrados
     */
    @Transactional(readOnly = true)
    public List<BloqueioAgenda> listar() {
        return bloqueios.findAll(Sort.by("inicio", "id"));
    }

    /**
     * Busca um bloqueio pelo identificador.
     *
     * @param id identificador
     * @return bloqueio
     * @throws BloqueioAgendaNaoEncontradoException se não existir
     */
    @Transactional(readOnly = true)
    public BloqueioAgenda buscar(Long id) {
        return bloqueios.findById(id).orElseThrow(() -> new BloqueioAgendaNaoEncontradoException(id));
    }

    /**
     * Cria um bloqueio de agenda.
     *
     * @param profissionalId profissional afetado, ou {@code null} para bloqueio geral
     * @param inicio início do bloqueio
     * @param fim fim do bloqueio (posterior ao início)
     * @param motivo motivo do bloqueio
     * @return bloqueio criado
     * @throws ResponseStatusException 400 se o intervalo for inválido ou o profissional não existir
     */
    public BloqueioAgenda criar(Long profissionalId, LocalDateTime inicio, LocalDateTime fim, String motivo) {
        validarIntervalo(inicio, fim);
        Profissional profissional = resolverProfissional(profissionalId);
        return bloqueios.save(new BloqueioAgenda(profissional, inicio, fim, motivo.trim()));
    }

    /**
     * Atualiza um bloqueio de agenda.
     *
     * @param id identificador do bloqueio
     * @param profissionalId profissional afetado, ou {@code null} para bloqueio geral
     * @param inicio novo início
     * @param fim novo fim (posterior ao início)
     * @param motivo novo motivo
     * @return bloqueio atualizado
     * @throws BloqueioAgendaNaoEncontradoException se o bloqueio não existir
     * @throws ResponseStatusException 400 se o intervalo for inválido ou o profissional não existir
     */
    public BloqueioAgenda atualizar(Long id, Long profissionalId, LocalDateTime inicio, LocalDateTime fim,
            String motivo) {
        BloqueioAgenda bloqueio = buscar(id);
        validarIntervalo(inicio, fim);
        Profissional profissional = resolverProfissional(profissionalId);
        bloqueio.atualizar(profissional, inicio, fim, motivo.trim());
        return bloqueio;
    }

    /**
     * Remove um bloqueio de agenda.
     *
     * @param id identificador
     * @throws BloqueioAgendaNaoEncontradoException se não existir
     */
    public void remover(Long id) {
        bloqueios.delete(buscar(id));
    }

    private Profissional resolverProfissional(Long profissionalId) {
        if (profissionalId == null) {
            return null;
        }
        return profissionais.findById(profissionalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Profissional inexistente: " + profissionalId));
    }

    private static void validarIntervalo(LocalDateTime inicio, LocalDateTime fim) {
        if (!inicio.isBefore(fim)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O fim do bloqueio deve ser posterior ao início");
        }
    }
}

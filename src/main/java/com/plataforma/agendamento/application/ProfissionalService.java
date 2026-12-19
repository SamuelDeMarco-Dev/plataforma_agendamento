package com.plataforma.agendamento.application;

import com.plataforma.agendamento.domain.HorarioAtendimento;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.infrastructure.HorarioAtendimentoRepository;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.HorarioResponse;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Casos de uso de profissionais e seus horários de atendimento.
 */
@Service
@Transactional
public class ProfissionalService {

    private final ProfissionalRepository profissionais;
    private final HorarioAtendimentoRepository horarios;
    private final ServicoRepository servicos;

    /**
     * Cria o serviço.
     *
     * @param profissionais repositório de profissionais
     * @param horarios repositório de horários
     * @param servicos repositório de serviços
     */
    public ProfissionalService(ProfissionalRepository profissionais, HorarioAtendimentoRepository horarios,
            ServicoRepository servicos) {
        this.profissionais = profissionais;
        this.horarios = horarios;
        this.servicos = servicos;
    }

    /**
     * Lista todos os profissionais.
     *
     * @return profissionais
     */
    @Transactional(readOnly = true)
    public List<ProfissionalResponse> listar() {
        return profissionais.findAll().stream().map(ProfissionalResponse::de).toList();
    }

    /**
     * Busca um profissional.
     *
     * @param id identificador
     * @return profissional
     * @throws ResponseStatusException 404 se não existir
     */
    @Transactional(readOnly = true)
    public ProfissionalResponse buscar(Long id) {
        return ProfissionalResponse.de(obter(id));
    }

    /**
     * Cria um profissional.
     *
     * @param req dados
     * @return profissional criado
     * @throws ResponseStatusException 409 se o e-mail já estiver em uso, 400 se algum serviço não existir
     */
    public ProfissionalResponse criar(ProfissionalRequest req) {
        if (profissionais.existsByEmailIgnoreCase(req.email())) {
            throw emailEmUso();
        }
        validarServicos(req.servicoIds());
        Profissional p = new Profissional(req.nome(), req.email(), ativo(req), req.servicoIds());
        return ProfissionalResponse.de(profissionais.save(p));
    }

    /**
     * Atualiza um profissional.
     *
     * @param id identificador
     * @param req dados
     * @return profissional atualizado
     * @throws ResponseStatusException 404 se não existir, 409 se o e-mail já estiver em uso, 400 se algum
     *         serviço não existir
     */
    public ProfissionalResponse atualizar(Long id, ProfissionalRequest req) {
        Profissional p = obter(id);
        if (profissionais.existsByEmailIgnoreCaseAndIdNot(req.email(), id)) {
            throw emailEmUso();
        }
        validarServicos(req.servicoIds());
        p.atualizar(req.nome(), req.email(), ativo(req), req.servicoIds());
        return ProfissionalResponse.de(p);
    }

    /**
     * Remove um profissional e seus horários.
     *
     * @param id identificador
     * @throws ResponseStatusException 404 se não existir
     */
    public void remover(Long id) {
        Profissional p = obter(id);
        horarios.deleteAll(horarios.findByProfissionalIdOrderByDiaSemanaAscInicioAsc(id));
        profissionais.delete(p);
    }

    /**
     * Lista os horários de atendimento de um profissional.
     *
     * @param profissionalId identificador do profissional
     * @return horários ordenados por dia e início
     * @throws ResponseStatusException 404 se o profissional não existir
     */
    @Transactional(readOnly = true)
    public List<HorarioResponse> listarHorarios(Long profissionalId) {
        obter(profissionalId);
        return horarios.findByProfissionalIdOrderByDiaSemanaAscInicioAsc(profissionalId).stream()
                .map(HorarioResponse::de).toList();
    }

    /**
     * Cadastra um horário de atendimento, sem sobreposição com os existentes.
     *
     * @param profissionalId identificador do profissional
     * @param req dados do horário
     * @return horário criado
     * @throws ResponseStatusException 404 se o profissional não existir, 400 se o intervalo for
     *         inválido, 409 se houver sobreposição
     */
    public HorarioResponse adicionarHorario(Long profissionalId, HorarioRequest req) {
        Profissional p = obter(profissionalId);
        if (!req.inicio().isBefore(req.fim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O horário de fim deve ser posterior ao de início");
        }
        boolean conflito = horarios.findByProfissionalIdOrderByDiaSemanaAscInicioAsc(profissionalId).stream()
                .anyMatch(h -> h.sobrepoe(req.diaSemana(), req.inicio(), req.fim()));
        if (conflito) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Horário sobrepõe outro já cadastrado");
        }
        HorarioAtendimento novo = new HorarioAtendimento(p, req.diaSemana(), req.inicio(), req.fim());
        return HorarioResponse.de(horarios.save(novo));
    }

    /**
     * Remove um horário de atendimento.
     *
     * @param profissionalId identificador do profissional
     * @param horarioId identificador do horário
     * @throws ResponseStatusException 404 se o horário não existir para o profissional
     */
    public void removerHorario(Long profissionalId, Long horarioId) {
        HorarioAtendimento h = horarios.findByIdAndProfissionalId(horarioId, profissionalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Horário não encontrado"));
        horarios.delete(h);
    }

    private Profissional obter(Long id) {
        return profissionais.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profissional não encontrado"));
    }

    private void validarServicos(Set<Long> ids) {
        if (ids != null && servicos.findAllById(ids).size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Serviço inexistente em servicoIds");
        }
    }

    private static boolean ativo(ProfissionalRequest req) {
        return req.ativo() == null || req.ativo();
    }

    private static ResponseStatusException emailEmUso() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "E-mail já cadastrado");
    }
}

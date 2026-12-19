package com.plataforma.agendamento.application.agendamento;

import com.plataforma.agendamento.application.agendamento.regra.ContextoAgendamento;
import com.plataforma.agendamento.application.agendamento.regra.RegraAgendamento;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de agendamentos, com validação de horário e conflito.
 */
@Service
@Transactional
public class AgendamentoService {

    private final AgendamentoRepository agendamentos;
    private final ClienteRepository clientes;
    private final ProfissionalRepository profissionais;
    private final ServicoRepository servicos;
    private final List<RegraAgendamento> regras;

    /**
     * Cria o serviço.
     *
     * @param agendamentos repositório de agendamentos
     * @param clientes repositório de clientes
     * @param profissionais repositório de profissionais
     * @param servicos repositório de serviços
     * @param regras regras de agendamento, aplicadas em cadeia na ordem informada
     */
    public AgendamentoService(AgendamentoRepository agendamentos, ClienteRepository clientes,
            ProfissionalRepository profissionais, ServicoRepository servicos,
            List<RegraAgendamento> regras) {
        this.agendamentos = agendamentos;
        this.clientes = clientes;
        this.profissionais = profissionais;
        this.servicos = servicos;
        this.regras = List.copyOf(regras);
    }

    /**
     * Lista os agendamentos ordenados por início.
     *
     * @return agendamentos
     */
    @Transactional(readOnly = true)
    public List<Agendamento> listar() {
        return agendamentos.findAll(Sort.by("inicio", "id"));
    }

    /**
     * Busca um agendamento.
     *
     * @param id id
     * @return agendamento
     * @throws AgendamentoNaoEncontradoException se não existir
     */
    @Transactional(readOnly = true)
    public Agendamento buscar(Long id) {
        return agendamentos.findById(id).orElseThrow(() -> new AgendamentoNaoEncontradoException(id));
    }

    /**
     * Cria um agendamento.
     *
     * @param clienteId cliente
     * @param profissionalId profissional
     * @param servicoId serviço
     * @param inicio início
     * @return agendamento criado
     * @throws RegraAgendamentoException se violar alguma regra de negócio
     * @throws ConflitoAgendamentoException se sobrepor outro agendamento ativo do profissional
     */
    public Agendamento criar(Long clienteId, Long profissionalId, Long servicoId, LocalDateTime inicio) {
        Cliente cliente = clientes.findById(clienteId)
                .orElseThrow(() -> new RegraAgendamentoException("Cliente inexistente: " + clienteId));
        Profissional profissional = profissionais.findById(profissionalId)
                .filter(Profissional::isAtivo)
                .orElseThrow(() -> new RegraAgendamentoException(
                        "Profissional inexistente ou inativo: " + profissionalId));
        Servico servico = servicos.findById(servicoId)
                .filter(Servico::isAtivo)
                .orElseThrow(() -> new RegraAgendamentoException("Serviço inexistente ou inativo: " + servicoId));
        aplicarRegras(ContextoAgendamento.de(profissional, servico, inicio, null));
        return agendamentos.save(new Agendamento(cliente, profissional, servico, inicio));
    }

    /**
     * Cancela um agendamento.
     *
     * @param id id
     * @return agendamento cancelado
     * @throws AgendamentoNaoEncontradoException se não existir
     * @throws TransicaoStatusInvalidaException se já estiver cancelado
     */
    public Agendamento cancelar(Long id) {
        Agendamento agendamento = buscar(id);
        if (!agendamento.isAtivo()) {
            throw new TransicaoStatusInvalidaException("cancelar", agendamento.getStatus());
        }
        agendamento.cancelar();
        return agendamento;
    }

    /**
     * Remarca um agendamento ativo para um novo início, revalidando passado, horário de atendimento
     * e conflito com os demais agendamentos ativos do profissional.
     *
     * @param id id
     * @param novoInicio novo início
     * @return agendamento remarcado
     * @throws AgendamentoNaoEncontradoException se não existir
     * @throws TransicaoStatusInvalidaException se não estiver ativo
     * @throws RegraAgendamentoException se violar alguma regra de negócio
     * @throws ConflitoAgendamentoException se sobrepor outro agendamento ativo do profissional
     */
    public Agendamento remarcar(Long id, LocalDateTime novoInicio) {
        Agendamento agendamento = buscar(id);
        if (!agendamento.isAtivo()) {
            throw new TransicaoStatusInvalidaException("remarcar", agendamento.getStatus());
        }
        aplicarRegras(ContextoAgendamento.de(agendamento.getProfissional(), agendamento.getServico(),
                novoInicio, id));
        agendamento.remarcar(novoInicio);
        return agendamento;
    }

    private void aplicarRegras(ContextoAgendamento contexto) {
        regras.forEach(regra -> regra.validar(contexto));
    }
}

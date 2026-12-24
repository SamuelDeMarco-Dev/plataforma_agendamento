package com.plataforma.agendamento.application.agendamento;

import com.plataforma.agendamento.application.agendamento.regra.ContextoAgendamento;
import com.plataforma.agendamento.application.agendamento.regra.RegraAgendamento;
import com.plataforma.agendamento.application.notificacao.AgendamentoCriadoEvent;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Casos de uso de agendamentos, com validação de horário, conflito, filtros e gestão administrativa.
 */
@Service
@Transactional
public class AgendamentoService {

    private static final int TAMANHO_MAXIMO_PAGINA = 100;
    private static final Sort ORDEM_PADRAO = Sort.by("inicio", "id");

    private final AgendamentoRepository agendamentos;
    private final ClienteRepository clientes;
    private final ProfissionalRepository profissionais;
    private final ServicoRepository servicos;
    private final List<RegraAgendamento> regras;
    private final Clock clock;
    private final ApplicationEventPublisher eventos;

    /**
     * Cria o serviço.
     *
     * @param agendamentos repositório de agendamentos
     * @param clientes repositório de clientes
     * @param profissionais repositório de profissionais
     * @param servicos repositório de serviços
     * @param regras regras de agendamento, aplicadas em cadeia na ordem informada
     * @param clock relógio usado para determinar a data atual no resumo do dia
     * @param eventos publicador de eventos de agendamento criado
     */
    public AgendamentoService(AgendamentoRepository agendamentos, ClienteRepository clientes,
            ProfissionalRepository profissionais, ServicoRepository servicos,
            List<RegraAgendamento> regras, Clock clock, ApplicationEventPublisher eventos) {
        this.agendamentos = agendamentos;
        this.clientes = clientes;
        this.profissionais = profissionais;
        this.servicos = servicos;
        this.regras = List.copyOf(regras);
        this.clock = clock;
        this.eventos = eventos;
    }

    /**
     * Lista os agendamentos filtrados e paginados, ordenados por início e id.
     *
     * @param filtro critérios opcionais de filtragem (dia ou período, profissional e status)
     * @param pagina índice da página (base 0)
     * @param tamanho quantidade máxima de itens por página (1 a 100)
     * @return página de agendamentos
     * @throws ResponseStatusException 400 se os parâmetros de filtro ou paginação forem inválidos
     */
    @Transactional(readOnly = true)
    public Page<Agendamento> listar(FiltroAgendamento filtro, int pagina, int tamanho) {
        if (pagina < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A página deve ser maior ou igual a zero");
        }
        if (tamanho < 1 || tamanho > TAMANHO_MAXIMO_PAGINA) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O tamanho da página deve estar entre 1 e " + TAMANHO_MAXIMO_PAGINA);
        }
        if (filtro.data() != null && (filtro.dataInicio() != null || filtro.dataFim() != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Informe 'data' ou o período ('dataInicio'/'dataFim'), não ambos");
        }
        if (filtro.dataInicio() != null && filtro.dataFim() != null
                && filtro.dataInicio().isAfter(filtro.dataFim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "dataInicio deve ser anterior ou igual a dataFim");
        }
        LocalDateTime inicioInclusivo = null;
        LocalDateTime fimExclusivo = null;
        if (filtro.data() != null) {
            inicioInclusivo = filtro.data().atStartOfDay();
            fimExclusivo = filtro.data().plusDays(1).atStartOfDay();
        } else {
            if (filtro.dataInicio() != null) {
                inicioInclusivo = filtro.dataInicio().atStartOfDay();
            }
            if (filtro.dataFim() != null) {
                fimExclusivo = filtro.dataFim().plusDays(1).atStartOfDay();
            }
        }
        Pageable pageable = PageRequest.of(pagina, tamanho, ORDEM_PADRAO);
        return agendamentos.findAll(
                especificacao(inicioInclusivo, fimExclusivo, filtro.profissionalId(), filtro.status()),
                pageable);
    }

    /**
     * Calcula o resumo consolidado dos agendamentos de um dia.
     *
     * @param data dia de referência; quando nula, utiliza a data atual do relógio
     * @param profissionalId filtro opcional por profissional
     * @return totais por status e receitas prevista e realizada
     */
    @Transactional(readOnly = true)
    public ResumoDiaAgendamentos resumoDia(LocalDate data, Long profissionalId) {
        LocalDate dia = data != null ? data : LocalDate.now(clock);
        List<Agendamento> doDia = agendamentos.findAll(
                especificacao(dia.atStartOfDay(), dia.plusDays(1).atStartOfDay(), profissionalId, null));
        long agendados = 0;
        long concluidos = 0;
        long cancelados = 0;
        long naoCompareceram = 0;
        BigDecimal receitaPrevista = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal receitaRealizada = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (Agendamento a : doDia) {
            BigDecimal preco = a.getServico().getPreco();
            if (a.getStatus() == StatusAgendamento.AGENDADO) {
                agendados++;
                receitaPrevista = receitaPrevista.add(preco);
            } else if (a.getStatus() == StatusAgendamento.CONCLUIDO) {
                concluidos++;
                receitaPrevista = receitaPrevista.add(preco);
                receitaRealizada = receitaRealizada.add(preco);
            } else if (a.getStatus() == StatusAgendamento.CANCELADO) {
                cancelados++;
            } else if (a.getStatus() == StatusAgendamento.NAO_COMPARECEU) {
                naoCompareceram++;
            }
        }
        return new ResumoDiaAgendamentos(dia, doDia.size(), agendados, concluidos, cancelados,
                naoCompareceram, receitaPrevista, receitaRealizada);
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
        Profissional profissional = buscarProfissionalAtivo(profissionalId);
        Servico servico = buscarServicoAtivo(servicoId);
        aplicarRegras(ContextoAgendamento.de(profissional, servico, inicio, null));
        return salvarNovo(new Agendamento(cliente, profissional, servico, inicio));
    }

    /**
     * Cria um agendamento pelo fluxo público, reutilizando o cliente existente pelo WhatsApp ou
     * cadastrando um novo cliente sem e-mail somente após todas as regras de agendamento passarem.
     *
     * @param nome nome da cliente
     * @param whatsapp número de WhatsApp no formato E.164 BR
     * @param profissionalId profissional
     * @param servicoId serviço
     * @param inicio início
     * @return agendamento criado
     * @throws RegraAgendamentoException se violar alguma regra de negócio
     * @throws ConflitoAgendamentoException se sobrepor outro agendamento ativo ou bloqueio de agenda
     */
    public Agendamento criarPublico(String nome, String whatsapp, Long profissionalId, Long servicoId,
            LocalDateTime inicio) {
        Profissional profissional = buscarProfissionalAtivo(profissionalId);
        Servico servico = buscarServicoAtivo(servicoId);
        aplicarRegras(ContextoAgendamento.de(profissional, servico, inicio, null));
        Cliente cliente = clientes.findFirstByTelefoneAndGoogleSubjectIsNullOrderByIdAsc(whatsapp)
                .orElseGet(() -> clientes.save(new Cliente(nome.trim(), null, whatsapp)));
        return salvarNovo(new Agendamento(cliente, profissional, servico, inicio));
    }

    private Agendamento salvarNovo(Agendamento novo) {
        Agendamento salvo = agendamentos.save(novo);
        eventos.publishEvent(new AgendamentoCriadoEvent(salvo.getId()));
        return salvo;
    }

    private Profissional buscarProfissionalAtivo(Long profissionalId) {
        return profissionais.findById(profissionalId)
                .filter(Profissional::isAtivo)
                .orElseThrow(() -> new RegraAgendamentoException(
                        "Profissional inexistente ou inativo: " + profissionalId));
    }

    private Servico buscarServicoAtivo(Long servicoId) {
        return servicos.findById(servicoId)
                .filter(Servico::isAtivo)
                .orElseThrow(() -> new RegraAgendamentoException("Serviço inexistente ou inativo: " + servicoId));
    }

    /**
     * Cancela um agendamento.
     *
     * @param id id
     * @return agendamento cancelado
     * @throws AgendamentoNaoEncontradoException se não existir
     * @throws TransicaoStatusInvalidaException se não estiver ativo
     */
    public Agendamento cancelar(Long id) {
        Agendamento agendamento = buscarAtivo(id, "cancelar");
        agendamento.cancelar();
        return agendamento;
    }

    /**
     * Marca um agendamento ativo como concluído.
     *
     * @param id id
     * @return agendamento concluído
     * @throws AgendamentoNaoEncontradoException se não existir
     * @throws TransicaoStatusInvalidaException se não estiver ativo
     */
    public Agendamento concluir(Long id) {
        Agendamento agendamento = buscarAtivo(id, "concluir");
        agendamento.concluir();
        return agendamento;
    }

    /**
     * Marca um agendamento ativo como não compareceu.
     *
     * @param id id
     * @return agendamento atualizado
     * @throws AgendamentoNaoEncontradoException se não existir
     * @throws TransicaoStatusInvalidaException se não estiver ativo
     */
    public Agendamento marcarNaoCompareceu(Long id) {
        Agendamento agendamento = buscarAtivo(id, "marcar como não compareceu");
        agendamento.marcarNaoCompareceu();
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
        Agendamento agendamento = buscarAtivo(id, "remarcar");
        aplicarRegras(ContextoAgendamento.de(agendamento.getProfissional(), agendamento.getServico(),
                novoInicio, id));
        agendamento.remarcar(novoInicio);
        return agendamento;
    }

    private Agendamento buscarAtivo(Long id, String operacao) {
        Agendamento agendamento = buscar(id);
        if (!agendamento.isAtivo()) {
            throw new TransicaoStatusInvalidaException(operacao, agendamento.getStatus());
        }
        return agendamento;
    }

    private Specification<Agendamento> especificacao(LocalDateTime inicioInclusivo, LocalDateTime fimExclusivo,
            Long profissionalId, StatusAgendamento status) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (inicioInclusivo != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("inicio"), inicioInclusivo));
            }
            if (fimExclusivo != null) {
                predicates.add(cb.lessThan(root.get("inicio"), fimExclusivo));
            }
            if (profissionalId != null) {
                predicates.add(cb.equal(root.get("profissional").get("id"), profissionalId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private void aplicarRegras(ContextoAgendamento contexto) {
        regras.forEach(regra -> regra.validar(contexto));
    }
}

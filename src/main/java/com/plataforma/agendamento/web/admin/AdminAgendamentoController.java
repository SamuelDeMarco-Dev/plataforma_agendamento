package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.application.agendamento.AgendamentoNaoEncontradoException;
import com.plataforma.agendamento.application.agendamento.AgendamentoService;
import com.plataforma.agendamento.application.agendamento.ConflitoAgendamentoException;
import com.plataforma.agendamento.application.agendamento.FiltroAgendamento;
import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import com.plataforma.agendamento.application.agendamento.TransicaoStatusInvalidaException;
import com.plataforma.agendamento.application.cliente.ClienteService;
import com.plataforma.agendamento.application.cliente.EmailJaCadastradoException;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import jakarta.validation.Valid;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Telas MVC de gestão administrativa de agendamentos: filtros, paginação, criação,
 * cadastro rápido de cliente, transições de status e remarcação.
 */
@Controller
@RequestMapping("/admin/agendamentos")
public class AdminAgendamentoController {

    private static final String REDIRECT_LISTA = "redirect:/admin/agendamentos";
    private static final String REDIRECT_DASHBOARD = "redirect:/admin";
    private static final String REDIRECT_AGENDA = "redirect:/admin/agenda";
    private static final int TAMANHO_PADRAO = 15;

    private final AgendamentoService agendamentoService;
    private final ClienteService clienteService;
    private final ProfissionalService profissionalService;
    private final ServicoService servicoService;
    private final Clock clock;

    /**
     * Cria o controller de gestão de agendamentos.
     *
     * @param agendamentoService serviço de agendamentos
     * @param clienteService serviço de clientes
     * @param profissionalService serviço de profissionais
     * @param servicoService serviço de serviços
     * @param clock relógio de referência
     */
    public AdminAgendamentoController(AgendamentoService agendamentoService, ClienteService clienteService,
            ProfissionalService profissionalService, ServicoService servicoService, Clock clock) {
        this.agendamentoService = agendamentoService;
        this.clienteService = clienteService;
        this.profissionalService = profissionalService;
        this.servicoService = servicoService;
        this.clock = clock;
    }

    /**
     * Exibe a tela de gestão de agendamentos com filtros, paginação e resumo do dia.
     *
     * @param data filtro opcional por dia específico
     * @param dataInicio início opcional do período
     * @param dataFim fim opcional do período
     * @param profissionalId filtro opcional por profissional
     * @param status filtro opcional por status
     * @param novoProfissionalId profissional pré-selecionado no cadastro (vindo da agenda)
     * @param novoInicio data e hora pré-preenchidas no cadastro (vindo da agenda)
     * @param pagina página solicitada (base 0)
     * @param model modelo da view
     * @return template de agendamentos
     */
    @GetMapping
    public String listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) Long profissionalId,
            @RequestParam(required = false) StatusAgendamento status,
            @RequestParam(required = false) Long novoProfissionalId,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime novoInicio,
            @RequestParam(defaultValue = "0") int pagina,
            Model model) {
        FiltroAgendamento filtro = new FiltroAgendamento(data, dataInicio, dataFim, profissionalId, status);
        Page<Agendamento> resultados;
        try {
            resultados = agendamentoService.listar(filtro, Math.max(0, pagina), TAMANHO_PADRAO);
        } catch (ResponseStatusException ex) {
            model.addAttribute("erroFiltro",
                    ex.getReason() != null ? ex.getReason() : "Parâmetros de filtro inválidos.");
            resultados = agendamentoService.listar(new FiltroAgendamento(null, null, null, null, null),
                    0, TAMANHO_PADRAO);
        }
        LocalDate diaResumo = data != null ? data : LocalDate.now(clock);
        model.addAttribute("abaAtiva", "agendamentos");
        model.addAttribute("pagina", resultados);
        model.addAttribute("resumoDia", agendamentoService.resumoDia(diaResumo, profissionalId));
        model.addAttribute("filtroData", data);
        model.addAttribute("filtroDataInicio", dataInicio);
        model.addAttribute("filtroDataFim", dataFim);
        model.addAttribute("filtroProfissionalId", profissionalId);
        model.addAttribute("filtroStatus", status);
        model.addAttribute("statuses", StatusAgendamento.values());
        model.addAttribute("clientes", clienteService.listar());
        model.addAttribute("profissionais", profissionalService.listar());
        model.addAttribute("servicos", servicoService.listar());
        if (!model.containsAttribute("agendamentoForm")) {
            AgendamentoForm novo = new AgendamentoForm();
            novo.setProfissionalId(novoProfissionalId);
            novo.setInicio(novoInicio);
            model.addAttribute("agendamentoForm", novo);
        }
        if (!model.containsAttribute("clienteForm")) {
            model.addAttribute("clienteForm", new ClienteRapidoForm());
        }
        return "admin/agendamentos";
    }

    /**
     * Cria um novo agendamento aplicando todas as regras de negócio.
     *
     * @param form dados do agendamento
     * @param bindingResult resultado da validação
     * @param redirect atributos de flash
     * @return redirecionamento para a lista
     */
    @PostMapping
    public String criar(@Valid @ModelAttribute("agendamentoForm") AgendamentoForm form,
            BindingResult bindingResult, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            redirect.addFlashAttribute("erro", "Preencha todos os campos do agendamento corretamente.");
            return REDIRECT_LISTA;
        }
        try {
            agendamentoService.criar(form.getClienteId(), form.getProfissionalId(),
                    form.getServicoId(), form.getInicio());
            redirect.addFlashAttribute("sucesso", "Agendamento criado com sucesso.");
        } catch (RegraAgendamentoException | ConflitoAgendamentoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return REDIRECT_LISTA;
    }

    /**
     * Cadastra rapidamente um cliente para uso imediato na criação de agendamentos.
     *
     * @param form dados do cliente
     * @param bindingResult resultado da validação
     * @param redirect atributos de flash
     * @return redirecionamento para a lista
     */
    @PostMapping("/clientes")
    public String criarClienteRapido(@Valid @ModelAttribute("clienteForm") ClienteRapidoForm form,
            BindingResult bindingResult, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            redirect.addFlashAttribute("erro", "Verifique os dados do cliente (nome, e-mail válido e telefone).");
            return REDIRECT_LISTA;
        }
        try {
            clienteService.criar(form.getNome(), form.getEmail(), form.getTelefone());
            redirect.addFlashAttribute("sucesso", "Cliente cadastrado com sucesso.");
        } catch (EmailJaCadastradoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return REDIRECT_LISTA;
    }

    /**
     * Marca um agendamento como concluído.
     *
     * @param id identificador do agendamento
     * @param origem página de origem ({@code dashboard}, {@code agenda} ou {@code agendamentos})
     * @param redirect atributos de flash
     * @return redirecionamento para a origem
     */
    @PostMapping("/{id}/concluir")
    public String concluir(@PathVariable Long id, @RequestParam(required = false) String origem,
            RedirectAttributes redirect) {
        try {
            agendamentoService.concluir(id);
            redirect.addFlashAttribute("sucesso", "Agendamento marcado como concluído.");
        } catch (AgendamentoNaoEncontradoException | TransicaoStatusInvalidaException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return destino(origem);
    }

    /**
     * Marca um agendamento como não compareceu.
     *
     * @param id identificador do agendamento
     * @param origem página de origem ({@code dashboard}, {@code agenda} ou {@code agendamentos})
     * @param redirect atributos de flash
     * @return redirecionamento para a origem
     */
    @PostMapping("/{id}/nao-compareceu")
    public String naoCompareceu(@PathVariable Long id, @RequestParam(required = false) String origem,
            RedirectAttributes redirect) {
        try {
            agendamentoService.marcarNaoCompareceu(id);
            redirect.addFlashAttribute("sucesso", "Agendamento marcado como não compareceu.");
        } catch (AgendamentoNaoEncontradoException | TransicaoStatusInvalidaException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return destino(origem);
    }

    /**
     * Cancela um agendamento ativo.
     *
     * @param id identificador do agendamento
     * @param origem página de origem ({@code dashboard}, {@code agenda} ou {@code agendamentos})
     * @param redirect atributos de flash
     * @return redirecionamento para a origem
     */
    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, @RequestParam(required = false) String origem,
            RedirectAttributes redirect) {
        try {
            agendamentoService.cancelar(id);
            redirect.addFlashAttribute("sucesso", "Agendamento cancelado.");
        } catch (AgendamentoNaoEncontradoException | TransicaoStatusInvalidaException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return destino(origem);
    }

    /**
     * Remarca um agendamento ativo para uma nova data e hora.
     *
     * @param id identificador do agendamento
     * @param novoInicio nova data e hora de início
     * @param origem página de origem ({@code agenda} ou lista)
     * @param redirect atributos de flash
     * @return redirecionamento para a origem
     */
    @PostMapping("/{id}/remarcar")
    public String remarcar(@PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm") LocalDateTime novoInicio,
            @RequestParam(required = false) String origem, RedirectAttributes redirect) {
        if (novoInicio == null) {
            redirect.addFlashAttribute("erro", "Informe a nova data e hora para remarcar.");
            return destino(origem);
        }
        try {
            agendamentoService.remarcar(id, novoInicio);
            redirect.addFlashAttribute("sucesso", "Agendamento remarcado com sucesso.");
        } catch (AgendamentoNaoEncontradoException | TransicaoStatusInvalidaException
                | RegraAgendamentoException | ConflitoAgendamentoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return destino(origem);
    }

    private static String destino(String origem) {
        if ("dashboard".equals(origem)) {
            return REDIRECT_DASHBOARD;
        }
        return "agenda".equals(origem) ? REDIRECT_AGENDA : REDIRECT_LISTA;
    }
}

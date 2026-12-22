package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.application.agendamento.AgendamentoService;
import com.plataforma.agendamento.application.agendamento.FiltroAgendamento;
import com.plataforma.agendamento.application.agendamento.NovosAgendamentosService;
import com.plataforma.agendamento.application.agendamento.ResumoDiaAgendamentos;
import com.plataforma.agendamento.application.bloqueio.BloqueioAgendaService;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Dashboard administrativo: novos agendamentos desde a última visita, resumo do dia,
 * agendamentos de hoje, próximos agendamentos, indicadores operacionais e bloqueios futuros.
 */
@Controller
@RequestMapping("/admin")
public class AdminDashboardController {

    private static final int LIMITE_AGENDAMENTOS_HOJE = 50;
    private static final int LIMITE_PROXIMOS_BUSCA = 30;
    private static final int LIMITE_PROXIMOS_EXIBICAO = 6;
    private static final int DIAS_JANELA_PROXIMOS = 14;
    private static final int LIMITE_BLOQUEIOS = 5;

    private final AgendamentoService agendamentoService;
    private final NovosAgendamentosService novosAgendamentosService;
    private final ServicoService servicoService;
    private final ProfissionalService profissionalService;
    private final BloqueioAgendaService bloqueioService;
    private final Clock clock;

    /**
     * Cria o controller do dashboard administrativo.
     *
     * @param agendamentoService serviço de agendamentos
     * @param novosAgendamentosService serviço de novos agendamentos desde a última visita
     * @param servicoService serviço de serviços
     * @param profissionalService serviço de profissionais
     * @param bloqueioService serviço de bloqueios de agenda
     * @param clock relógio de referência
     */
    public AdminDashboardController(AgendamentoService agendamentoService,
            NovosAgendamentosService novosAgendamentosService, ServicoService servicoService,
            ProfissionalService profissionalService, BloqueioAgendaService bloqueioService, Clock clock) {
        this.agendamentoService = agendamentoService;
        this.novosAgendamentosService = novosAgendamentosService;
        this.servicoService = servicoService;
        this.profissionalService = profissionalService;
        this.bloqueioService = bloqueioService;
        this.clock = clock;
    }

    /**
     * Renderiza o dashboard principal do administrador e atualiza a marcação de última visita.
     *
     * @param request requisição HTTP
     * @param response resposta HTTP
     * @param model modelo da view
     * @return nome do template Thymeleaf
     */
    @GetMapping({"", "/"})
    public String dashboard(HttpServletRequest request, HttpServletResponse response, Model model) {
        LocalDate hoje = LocalDate.now(clock);
        LocalDateTime agora = LocalDateTime.now(clock);

        long ultimoIdVisto = AdminCookieVisita.lerUltimoIdVisto(request);
        List<Agendamento> novos = novosAgendamentosService.listarNovos(ultimoIdVisto);
        AdminCookieVisita.registrarVisita(request, response, novosAgendamentosService.obterMaiorId());

        ResumoDiaAgendamentos resumo = agendamentoService.resumoDia(hoje, null);
        List<Agendamento> agendamentosHoje = agendamentoService.listar(
                new FiltroAgendamento(hoje, null, null, null, null), 0, LIMITE_AGENDAMENTOS_HOJE).getContent();
        List<Agendamento> proximos = agendamentoService.listar(
                new FiltroAgendamento(null, hoje, hoje.plusDays(DIAS_JANELA_PROXIMOS), null,
                        StatusAgendamento.AGENDADO),
                0, LIMITE_PROXIMOS_BUSCA).getContent().stream()
                .filter(a -> !a.getInicio().isBefore(agora))
                .limit(LIMITE_PROXIMOS_EXIBICAO)
                .toList();
        List<BloqueioAgenda> bloqueiosAtivos = bloqueioService.listar().stream()
                .filter(b -> !b.getFim().isBefore(agora))
                .limit(LIMITE_BLOQUEIOS)
                .toList();

        List<Servico> servicos = servicoService.listar();
        List<ProfissionalResponse> profissionais = profissionalService.listar();

        model.addAttribute("abaAtiva", "dashboard");
        model.addAttribute("hoje", hoje);
        model.addAttribute("novosAgendamentos", novos);
        model.addAttribute("resumo", resumo);
        model.addAttribute("agendamentosHoje", agendamentosHoje);
        model.addAttribute("proximosAgendamentos", proximos);
        model.addAttribute("bloqueiosAtivos", bloqueiosAtivos);
        model.addAttribute("totalServicosAtivos", servicos.stream().filter(Servico::isAtivo).count());
        model.addAttribute("totalServicos", servicos.size());
        model.addAttribute("totalProfissionaisAtivos",
                profissionais.stream().filter(ProfissionalResponse::ativo).count());
        model.addAttribute("totalProfissionais", profissionais.size());
        boolean temServico = servicos.stream().anyMatch(Servico::isAtivo);
        boolean temProfissional = profissionais.stream().anyMatch(ProfissionalResponse::ativo);
        boolean temVinculo = profissionais.stream()
                .anyMatch(p -> p.ativo() && !p.servicoIds().isEmpty());
        boolean temHorarios = profissionais.stream()
                .anyMatch(p -> p.ativo() && !profissionalService.listarHorarios(p.id()).isEmpty());
        model.addAttribute("checklistServico", temServico);
        model.addAttribute("checklistProfissional", temProfissional);
        model.addAttribute("checklistVinculo", temVinculo);
        model.addAttribute("checklistHorarios", temHorarios);
        model.addAttribute("checklistCompleto", temServico && temProfissional && temVinculo && temHorarios);
        return "admin/dashboard";
    }

    /**
     * Marca todos os agendamentos existentes até o momento como vistos pelo administrador.
     *
     * @param request requisição HTTP
     * @param response resposta HTTP
     * @param redirect atributos de flash
     * @return redirecionamento para o dashboard
     */
    @PostMapping("/novos/marcar-vistos")
    public String marcarNovosComoVistos(HttpServletRequest request, HttpServletResponse response,
            RedirectAttributes redirect) {
        AdminCookieVisita.registrarVisita(request, response, novosAgendamentosService.obterMaiorId());
        redirect.addFlashAttribute("sucesso", "Novos agendamentos marcados como vistos.");
        return "redirect:/admin";
    }
}

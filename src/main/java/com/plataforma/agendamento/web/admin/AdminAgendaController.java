package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.ProfissionalService;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Página da visão de agenda (calendário dia/semana) do painel.
 */
@Controller
@RequestMapping("/admin/agenda")
public class AdminAgendaController {

    private final ProfissionalService profissionalService;
    private final Clock clock;

    /**
     * Cria o controller.
     *
     * @param profissionalService serviço de profissionais
     * @param clock relógio de referência
     */
    public AdminAgendaController(ProfissionalService profissionalService, Clock clock) {
        this.profissionalService = profissionalService;
        this.clock = clock;
    }

    /**
     * Exibe a agenda.
     *
     * @param data dia de referência (padrão: hoje)
     * @param model modelo da view
     * @return template da agenda
     */
    @GetMapping
    public String agenda(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            Model model) {
        model.addAttribute("abaAtiva", "agenda");
        model.addAttribute("dataInicial", data != null ? data : LocalDate.now(clock));
        model.addAttribute("profissionais", profissionalService.listar());
        return "admin/agenda";
    }
}

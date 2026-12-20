package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.application.bloqueio.BloqueioAgendaNaoEncontradoException;
import com.plataforma.agendamento.application.bloqueio.BloqueioAgendaService;
import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import jakarta.validation.Valid;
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
 * Telas MVC do CRUD de bloqueios de agenda (folgas, feriados e férias).
 */
@Controller
@RequestMapping("/admin/bloqueios")
public class AdminBloqueioController {

    private static final String REDIRECT_LISTA = "redirect:/admin/bloqueios";

    private final BloqueioAgendaService bloqueioService;
    private final ProfissionalService profissionalService;

    /**
     * Cria o controller de bloqueios.
     *
     * @param bloqueioService serviço de bloqueios de agenda
     * @param profissionalService serviço de profissionais para seleção
     */
    public AdminBloqueioController(BloqueioAgendaService bloqueioService, ProfissionalService profissionalService) {
        this.bloqueioService = bloqueioService;
        this.profissionalService = profissionalService;
    }

    /**
     * Exibe a lista de bloqueios e o formulário de criação ou edição.
     *
     * @param editar identificador opcional do bloqueio em edição
     * @param model modelo da view
     * @param redirect atributos de flash em caso de id inexistente
     * @return template de bloqueios ou redirecionamento
     */
    @GetMapping
    public String listar(@RequestParam(required = false) Long editar, Model model, RedirectAttributes redirect) {
        if (editar != null) {
            try {
                BloqueioAgenda existente = bloqueioService.buscar(editar);
                model.addAttribute("editandoId", existente.getId());
                model.addAttribute("form", BloqueioForm.de(existente));
            } catch (BloqueioAgendaNaoEncontradoException ex) {
                redirect.addFlashAttribute("erro", ex.getMessage());
                return REDIRECT_LISTA;
            }
        } else if (!model.containsAttribute("form")) {
            model.addAttribute("form", new BloqueioForm());
        }
        popularModelo(model);
        return "admin/bloqueios";
    }

    /**
     * Cria um novo bloqueio de agenda.
     *
     * @param form dados do formulário
     * @param bindingResult resultado da validação
     * @param model modelo em caso de erro
     * @param redirect atributos de flash
     * @return redirecionamento ou reexibição com erros
     */
    @PostMapping
    public String criar(@Valid @ModelAttribute("form") BloqueioForm form, BindingResult bindingResult,
            Model model, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            popularModelo(model);
            return "admin/bloqueios";
        }
        try {
            bloqueioService.criar(form.getProfissionalId(), form.getInicio(), form.getFim(), form.getMotivo());
            redirect.addFlashAttribute("sucesso", "Bloqueio cadastrado com sucesso.");
            return REDIRECT_LISTA;
        } catch (ResponseStatusException ex) {
            model.addAttribute("erroFormulario",
                    ex.getReason() != null ? ex.getReason() : "Dados inválidos para o bloqueio.");
            popularModelo(model);
            return "admin/bloqueios";
        }
    }

    /**
     * Atualiza um bloqueio de agenda existente.
     *
     * @param id identificador do bloqueio
     * @param form dados atualizados
     * @param bindingResult resultado da validação
     * @param model modelo em caso de erro
     * @param redirect atributos de flash
     * @return redirecionamento ou reexibição com erros
     */
    @PostMapping("/{id}")
    public String atualizar(@PathVariable Long id, @Valid @ModelAttribute("form") BloqueioForm form,
            BindingResult bindingResult, Model model, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("editandoId", id);
            popularModelo(model);
            return "admin/bloqueios";
        }
        try {
            bloqueioService.atualizar(id, form.getProfissionalId(), form.getInicio(), form.getFim(),
                    form.getMotivo());
            redirect.addFlashAttribute("sucesso", "Bloqueio atualizado com sucesso.");
            return REDIRECT_LISTA;
        } catch (BloqueioAgendaNaoEncontradoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
            return REDIRECT_LISTA;
        } catch (ResponseStatusException ex) {
            model.addAttribute("editandoId", id);
            model.addAttribute("erroFormulario",
                    ex.getReason() != null ? ex.getReason() : "Dados inválidos para o bloqueio.");
            popularModelo(model);
            return "admin/bloqueios";
        }
    }

    /**
     * Remove um bloqueio de agenda.
     *
     * @param id identificador do bloqueio
     * @param redirect atributos de flash
     * @return redirecionamento para a listagem
     */
    @PostMapping("/{id}/remover")
    public String remover(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            bloqueioService.remover(id);
            redirect.addFlashAttribute("sucesso", "Bloqueio removido com sucesso.");
        } catch (BloqueioAgendaNaoEncontradoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return REDIRECT_LISTA;
    }

    private void popularModelo(Model model) {
        model.addAttribute("abaAtiva", "bloqueios");
        model.addAttribute("bloqueios", bloqueioService.listar());
        model.addAttribute("profissionais", profissionalService.listar());
    }
}

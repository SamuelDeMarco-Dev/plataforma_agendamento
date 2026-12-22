package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import jakarta.validation.Valid;
import java.time.DayOfWeek;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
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
 * Telas MVC do CRUD de profissionais e gestão de horários de atendimento.
 */
@Controller
@RequestMapping("/admin/profissionais")
public class AdminProfissionalController {

    private static final String REDIRECT_LISTA = "redirect:/admin/profissionais";

    private final ProfissionalService profissionalService;
    private final ServicoService servicoService;

    /**
     * Cria o controller de profissionais.
     *
     * @param profissionalService serviço de profissionais e horários
     * @param servicoService serviço de serviços para associação
     */
    public AdminProfissionalController(ProfissionalService profissionalService, ServicoService servicoService) {
        this.profissionalService = profissionalService;
        this.servicoService = servicoService;
    }

    /**
     * Exibe a lista de profissionais e o formulário de cadastro ou edição.
     *
     * @param editar identificador opcional do profissional em edição
     * @param model modelo da view
     * @param redirect atributos de redirecionamento
     * @return template de profissionais ou redirecionamento
     */
    @GetMapping
    public String listar(@RequestParam(required = false) Long editar, Model model, RedirectAttributes redirect) {
        if (editar != null) {
            try {
                ProfissionalResponse existente = profissionalService.buscar(editar);
                model.addAttribute("editandoId", existente.id());
                model.addAttribute("form", ProfissionalForm.de(existente));
            } catch (ResponseStatusException ex) {
                redirect.addFlashAttribute("erro", extrairMensagem(ex));
                return REDIRECT_LISTA;
            }
        } else if (!model.containsAttribute("form")) {
            model.addAttribute("form", new ProfissionalForm());
        }
        popularLista(model);
        return "admin/profissionais";
    }

    /**
     * Cadastra um novo profissional.
     *
     * @param form dados do formulário
     * @param bindingResult resultado da validação
     * @param model modelo em caso de erro
     * @param redirect atributos de flash
     * @return redirecionamento ou reexibição com erros
     */
    @PostMapping
    public String criar(@Valid @ModelAttribute("form") ProfissionalForm form, BindingResult bindingResult,
            Model model, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            popularLista(model);
            return "admin/profissionais";
        }
        try {
            profissionalService.criar(new ProfissionalRequest(
                    form.getNome().trim(), form.getEmail().trim(), form.isAtivo(), form.getServicoIds()));
            redirect.addFlashAttribute("sucesso", "Profissional cadastrado com sucesso.");
            return REDIRECT_LISTA;
        } catch (ResponseStatusException ex) {
            model.addAttribute("erroFormulario", extrairMensagem(ex));
            popularLista(model);
            return "admin/profissionais";
        }
    }

    /**
     * Atualiza um profissional existente.
     *
     * @param id identificador do profissional
     * @param form dados atualizados
     * @param bindingResult resultado da validação
     * @param model modelo em caso de erro
     * @param redirect atributos de flash
     * @return redirecionamento ou reexibição com erros
     */
    @PostMapping("/{id}")
    public String atualizar(@PathVariable Long id, @Valid @ModelAttribute("form") ProfissionalForm form,
            BindingResult bindingResult, Model model, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("editandoId", id);
            popularLista(model);
            return "admin/profissionais";
        }
        try {
            profissionalService.atualizar(id, new ProfissionalRequest(
                    form.getNome().trim(), form.getEmail().trim(), form.isAtivo(), form.getServicoIds()));
            redirect.addFlashAttribute("sucesso", "Profissional atualizado com sucesso.");
            return REDIRECT_LISTA;
        } catch (ResponseStatusException ex) {
            model.addAttribute("editandoId", id);
            model.addAttribute("erroFormulario", extrairMensagem(ex));
            popularLista(model);
            return "admin/profissionais";
        }
    }

    /**
     * Remove um profissional e seus horários.
     *
     * @param id identificador do profissional
     * @param redirect atributos de flash
     * @return redirecionamento para a listagem
     */
    @PostMapping("/{id}/remover")
    public String remover(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            profissionalService.remover(id);
            redirect.addFlashAttribute("sucesso", "Profissional removido com sucesso.");
        } catch (ResponseStatusException ex) {
            redirect.addFlashAttribute("erro", extrairMensagem(ex));
        } catch (DataIntegrityViolationException ex) {
            redirect.addFlashAttribute("erro",
                    "Não foi possível remover o profissional pois existem agendamentos ou bloqueios vinculados.");
        }
        return REDIRECT_LISTA;
    }

    /**
     * Exibe os horários de atendimento de um profissional.
     *
     * @param id identificador do profissional
     * @param model modelo da view
     * @param redirect atributos de flash em caso de profissional inexistente
     * @return template de horários ou redirecionamento
     */
    @GetMapping("/{id}/horarios")
    public String listarHorarios(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        try {
            if (!model.containsAttribute("horarioForm")) {
                model.addAttribute("horarioForm", new HorarioForm());
            }
            popularHorarios(id, model);
            return "admin/profissional-horarios";
        } catch (ResponseStatusException ex) {
            redirect.addFlashAttribute("erro", extrairMensagem(ex));
            return REDIRECT_LISTA;
        }
    }

    /**
     * Adiciona uma faixa de horário de atendimento ao profissional.
     *
     * @param id identificador do profissional
     * @param form dados do horário
     * @param bindingResult resultado da validação
     * @param model modelo em caso de erro
     * @param redirect atributos de flash
     * @return redirecionamento ou reexibição com erros
     */
    @PostMapping("/{id}/horarios")
    public String adicionarHorario(@PathVariable Long id, @Valid @ModelAttribute("horarioForm") HorarioForm form,
            BindingResult bindingResult, Model model, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            popularHorarios(id, model);
            return "admin/profissional-horarios";
        }
        List<DayOfWeek> dias = form.getDias().isEmpty() ? List.of(form.getDiaSemana()) : form.getDias();
        try {
            for (DayOfWeek dia : dias) {
                profissionalService.adicionarHorario(id, new HorarioRequest(dia, form.getInicio(), form.getFim()));
            }
            redirect.addFlashAttribute("sucesso", dias.size() == 1 ? "Horário adicionado com sucesso."
                    : dias.size() + " horários adicionados com sucesso.");
            return "redirect:/admin/profissionais/" + id + "/horarios";
        } catch (ResponseStatusException ex) {
            model.addAttribute("erroFormulario", extrairMensagem(ex));
            popularHorarios(id, model);
            return "admin/profissional-horarios";
        }
    }

    /**
     * Remove um horário de atendimento do profissional.
     *
     * @param id identificador do profissional
     * @param horarioId identificador do horário
     * @param redirect atributos de flash
     * @return redirecionamento para a tela de horários
     */
    @PostMapping("/{id}/horarios/{horarioId}/remover")
    public String removerHorario(@PathVariable Long id, @PathVariable Long horarioId, RedirectAttributes redirect) {
        try {
            profissionalService.removerHorario(id, horarioId);
            redirect.addFlashAttribute("sucesso", "Horário removido com sucesso.");
        } catch (ResponseStatusException ex) {
            redirect.addFlashAttribute("erro", extrairMensagem(ex));
        }
        return "redirect:/admin/profissionais/" + id + "/horarios";
    }

    private void popularLista(Model model) {
        List<ProfissionalResponse> profissionais = profissionalService.listar();
        List<Servico> servicos = servicoService.listar();
        Map<Long, String> servicosPorId = servicos.stream()
                .collect(Collectors.toMap(Servico::getId, Servico::getNome, (a, b) -> a, LinkedHashMap::new));
        Map<Long, Integer> totalHorarios = new LinkedHashMap<>();
        for (ProfissionalResponse p : profissionais) {
            totalHorarios.put(p.id(), profissionalService.listarHorarios(p.id()).size());
        }
        model.addAttribute("abaAtiva", "profissionais");
        model.addAttribute("profissionais", profissionais);
        model.addAttribute("servicos", servicos);
        model.addAttribute("servicosPorId", servicosPorId);
        model.addAttribute("totalHorarios", totalHorarios);
    }

    private void popularHorarios(Long profissionalId, Model model) {
        model.addAttribute("abaAtiva", "profissionais");
        model.addAttribute("profissional", profissionalService.buscar(profissionalId));
        model.addAttribute("horarios", profissionalService.listarHorarios(profissionalId));
        model.addAttribute("diasSemana", DayOfWeek.values());
        model.addAttribute("servicosPorId", servicoService.listar().stream().collect(
                Collectors.toMap(Servico::getId, Servico::getNome, (a, b) -> a, LinkedHashMap::new)));
    }

    private static String extrairMensagem(ResponseStatusException ex) {
        return ex.getReason() != null ? ex.getReason() : "Não foi possível concluir a operação.";
    }
}

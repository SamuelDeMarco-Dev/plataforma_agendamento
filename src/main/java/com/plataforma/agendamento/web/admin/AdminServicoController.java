package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.ServicoNaoEncontradoException;
import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.domain.Servico;
import jakarta.validation.Valid;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Telas MVC do CRUD de serviços e valores no painel administrativo.
 */
@Controller
@RequestMapping("/admin/servicos")
public class AdminServicoController {

    private static final String REDIRECT_LISTA = "redirect:/admin/servicos";

    private final ServicoService servicoService;

    /**
     * Cria o controller de serviços.
     *
     * @param servicoService serviço de aplicação de serviços
     */
    public AdminServicoController(ServicoService servicoService) {
        this.servicoService = servicoService;
    }

    /**
     * Exibe a listagem de serviços e o formulário de cadastro ou edição.
     *
     * @param editar identificador opcional do serviço em edição
     * @param model modelo da view
     * @param redirect atributos de redirecionamento em caso de id inexistente
     * @return template de serviços ou redirecionamento
     */
    @GetMapping
    public String listar(@RequestParam(required = false) Long editar, Model model, RedirectAttributes redirect) {
        if (editar != null) {
            try {
                Servico existente = servicoService.buscar(editar);
                model.addAttribute("editandoId", existente.getId());
                model.addAttribute("form", ServicoForm.de(existente));
            } catch (ServicoNaoEncontradoException ex) {
                redirect.addFlashAttribute("erro", ex.getMessage());
                return REDIRECT_LISTA;
            }
        } else if (!model.containsAttribute("form")) {
            model.addAttribute("form", new ServicoForm());
        }
        popularModelo(model);
        return "admin/servicos";
    }

    /**
     * Cria um novo serviço.
     *
     * @param form dados do formulário
     * @param bindingResult resultado da validação
     * @param model modelo da view em caso de erro
     * @param redirect atributos de flash
     * @return redirecionamento ou reexibição com erros
     */
    @PostMapping
    public String criar(@Valid @ModelAttribute("form") ServicoForm form, BindingResult bindingResult,
            Model model, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            popularModelo(model);
            return "admin/servicos";
        }
        servicoService.criar(form.getNome().trim(), limparDescricao(form.getDescricao()),
                form.getDuracaoMinutos(), form.getPreco(), form.isAtivo());
        redirect.addFlashAttribute("sucesso", "Serviço cadastrado com sucesso.");
        return REDIRECT_LISTA;
    }

    /**
     * Atualiza um serviço existente.
     *
     * @param id identificador do serviço
     * @param form dados atualizados
     * @param bindingResult resultado da validação
     * @param model modelo da view em caso de erro
     * @param redirect atributos de flash
     * @return redirecionamento ou reexibição com erros
     */
    @PostMapping("/{id}")
    public String atualizar(@PathVariable Long id, @Valid @ModelAttribute("form") ServicoForm form,
            BindingResult bindingResult, Model model, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("editandoId", id);
            popularModelo(model);
            return "admin/servicos";
        }
        try {
            servicoService.atualizar(id, form.getNome().trim(), limparDescricao(form.getDescricao()),
                    form.getDuracaoMinutos(), form.getPreco(), form.isAtivo());
            redirect.addFlashAttribute("sucesso", "Serviço atualizado com sucesso.");
        } catch (ServicoNaoEncontradoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return REDIRECT_LISTA;
    }

    /**
     * Remove um serviço.
     *
     * @param id identificador do serviço
     * @param redirect atributos de flash
     * @return redirecionamento para a listagem
     */
    @PostMapping("/{id}/remover")
    public String remover(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            servicoService.remover(id);
            redirect.addFlashAttribute("sucesso", "Serviço removido com sucesso.");
        } catch (ServicoNaoEncontradoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        } catch (DataIntegrityViolationException ex) {
            redirect.addFlashAttribute("erro",
                    "Não foi possível remover o serviço pois existem registros vinculados. Desative-o em vez disso.");
        }
        return REDIRECT_LISTA;
    }

    private void popularModelo(Model model) {
        model.addAttribute("abaAtiva", "servicos");
        model.addAttribute("servicos", servicoService.listar());
    }

    private static String limparDescricao(String descricao) {
        return (descricao == null || descricao.isBlank()) ? null : descricao.trim();
    }
}

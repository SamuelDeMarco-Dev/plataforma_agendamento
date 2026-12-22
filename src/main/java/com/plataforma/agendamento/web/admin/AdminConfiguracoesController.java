package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.auth.AdminInvalidoException;
import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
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
 * Configurações do estabelecimento e gestão de administradores no painel.
 */
@Controller
@RequestMapping("/admin/configuracoes")
public class AdminConfiguracoesController {

    private static final String VIEW = "admin/configuracoes";
    private static final String REDIRECT = "redirect:/admin/configuracoes";

    private final EstabelecimentoService estabelecimentoService;
    private final AuthService authService;

    /**
     * Cria o controller.
     *
     * @param estabelecimentoService configurações do estabelecimento
     * @param authService gestão de administradores
     */
    public AdminConfiguracoesController(EstabelecimentoService estabelecimentoService, AuthService authService) {
        this.estabelecimentoService = estabelecimentoService;
        this.authService = authService;
    }

    /**
     * Exibe configurações e administradores.
     *
     * @param model modelo da view
     * @param authentication usuário autenticado
     * @return view de configurações
     */
    @GetMapping
    public String exibir(Model model, Authentication authentication) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", ConfiguracaoForm.de(estabelecimentoService.obter()));
        }
        popular(model, authentication);
        return VIEW;
    }

    /**
     * Salva as configurações do estabelecimento.
     *
     * @param form dados do formulário
     * @param bindingResult resultado da validação
     * @param model modelo em caso de erro
     * @param authentication usuário autenticado
     * @param redirect atributos de flash
     * @return redirecionamento ou reexibição com erros
     */
    @PostMapping
    public String salvar(@Valid @ModelAttribute("form") ConfiguracaoForm form, BindingResult bindingResult,
            Model model, Authentication authentication, RedirectAttributes redirect) {
        if (bindingResult.hasErrors()) {
            popular(model, authentication);
            return VIEW;
        }
        estabelecimentoService.atualizar(form.getNome().trim(), opcional(form.getDescricao()),
                opcional(form.getEndereco()), opcional(form.getWhatsapp()), opcional(form.getLogoUrl()),
                form.getFusoHorario().trim(), opcional(form.getCorDestaque()));
        estabelecimentoService.atualizarMensagens(opcional(form.getMsgConfirmacao()),
                opcional(form.getMsgLembrete()));
        estabelecimentoService.atualizarAntecedenciaMinima(form.getAntecedenciaMinimaHoras());
        redirect.addFlashAttribute("sucesso", "Configurações salvas com sucesso.");
        return REDIRECT;
    }

    /**
     * Adiciona um administrador por e-mail.
     *
     * @param email e-mail do novo administrador
     * @param redirect atributos de flash
     * @return redirecionamento
     */
    @PostMapping("/administradores")
    public String adicionar(@RequestParam String email, RedirectAttributes redirect) {
        try {
            authService.adicionarAdmin(email);
            redirect.addFlashAttribute("sucesso", "Administrador adicionado: " + email.trim().toLowerCase() + ".");
        } catch (AdminInvalidoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return REDIRECT;
    }

    /**
     * Remove o acesso de administrador.
     *
     * @param id identificador do usuário
     * @param authentication usuário autenticado
     * @param redirect atributos de flash
     * @return redirecionamento
     */
    @PostMapping("/administradores/{id}/remover")
    public String remover(@PathVariable Long id, Authentication authentication, RedirectAttributes redirect) {
        try {
            authService.removerAdmin(id, emailDe(authentication));
            redirect.addFlashAttribute("sucesso", "Acesso de administrador removido.");
        } catch (AdminInvalidoException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        }
        return REDIRECT;
    }

    private void popular(Model model, Authentication authentication) {
        model.addAttribute("abaAtiva", "configuracoes");
        model.addAttribute("admins", authService.listarAdmins());
        model.addAttribute("emailAtual", emailDe(authentication));
    }

    /**
     * Extrai o e-mail do usuário autenticado.
     *
     * @param authentication autenticação atual
     * @return e-mail em minúsculas ou vazio
     */
    static String emailDe(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof OAuth2User oauth) {
            String email = oauth.getAttribute("email");
            if (email != null) {
                return email.trim().toLowerCase(java.util.Locale.ROOT);
            }
        }
        return "";
    }

    private static String opcional(String valor) {
        return (valor == null || valor.isBlank()) ? null : valor.trim();
    }
}

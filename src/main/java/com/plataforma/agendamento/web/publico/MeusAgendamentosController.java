package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.cliente.ClienteContaService;
import com.plataforma.agendamento.application.cliente.MeusAgendamentosService;
import com.plataforma.agendamento.application.cliente.WhatsappEmUsoException;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.cliente.Cliente;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Área "Meus agendamentos" do cliente logado: próximos e anteriores (com link para o autoatendimento
 * por token), perfil simples (nome e WhatsApp) e sair.
 */
@Controller
public class MeusAgendamentosController {

    private final ClienteContaService contaService;
    private final MeusAgendamentosService agendamentosService;
    private final EstabelecimentoService estabelecimentoService;

    /**
     * Cria o controller.
     *
     * @param contaService vínculo e perfil do cliente
     * @param agendamentosService listagem de agendamentos do cliente
     * @param estabelecimentoService dados do cabeçalho
     */
    public MeusAgendamentosController(ClienteContaService contaService,
            MeusAgendamentosService agendamentosService, EstabelecimentoService estabelecimentoService) {
        this.contaService = contaService;
        this.agendamentosService = agendamentosService;
        this.estabelecimentoService = estabelecimentoService;
    }

    /**
     * Exibe agendamentos e perfil do cliente logado.
     *
     * @param authentication login do cliente
     * @param model modelo da view
     * @return view {@code publico/meus-agendamentos}
     */
    @GetMapping("/meus-agendamentos")
    public String exibir(Authentication authentication, Model model) {
        ClienteLogado logado = ClienteLogado.de(authentication);
        Cliente cliente = contaService.buscarConta(logado.subject(), logado.email()).orElse(null);
        model.addAttribute("estabelecimento", estabelecimentoService.obter());
        model.addAttribute("logado", logado);
        model.addAttribute("cliente", cliente);
        if (cliente != null) {
            model.addAttribute("agendamentos", agendamentosService.listar(cliente.getId()));
        }
        return "publico/meus-agendamentos";
    }

    /**
     * Atualiza nome e WhatsApp do perfil.
     *
     * @param nome nome
     * @param whatsapp WhatsApp (somente dígitos ou com máscara; normalizado para E.164 BR)
     * @param authentication login do cliente
     * @param redirect mensagens flash
     * @return redirecionamento para a área
     */
    @PostMapping("/meus-agendamentos/perfil")
    public String salvarPerfil(@RequestParam String nome, @RequestParam String whatsapp,
            Authentication authentication, RedirectAttributes redirect) {
        ClienteLogado logado = ClienteLogado.de(authentication);
        String e164 = normalizarWhatsapp(whatsapp);
        if (nome.isBlank() || nome.trim().length() > 120) {
            redirect.addFlashAttribute("erro", "Informe um nome de até 120 caracteres.");
        } else if (!e164.matches(ClienteContaService.REGEX_WHATSAPP_E164_BR)) {
            redirect.addFlashAttribute("erro", "Informe um WhatsApp válido com DDD (ex.: (11) 99999-0000).");
        } else {
            try {
                contaService.atualizarPerfil(logado.subject(), logado.email(), nome, e164);
                redirect.addFlashAttribute("sucesso", "Perfil atualizado.");
            } catch (WhatsappEmUsoException ex) {
                redirect.addFlashAttribute("erro", ex.getMessage());
            }
        }
        return "redirect:/meus-agendamentos";
    }

    private static String normalizarWhatsapp(String bruto) {
        String digitos = bruto == null ? "" : bruto.replaceAll("\\D", "");
        if ((digitos.length() == 12 || digitos.length() == 13) && digitos.startsWith("55")) {
            return "+" + digitos;
        }
        return digitos.length() == 10 || digitos.length() == 11 ? "+55" + digitos : "";
    }
}

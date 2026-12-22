package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Página de referência do design system (tokens e componentes base), restrita a administradores.
 */
@Controller
@RequestMapping("/admin/estilo")
public class AdminEstiloController {

    private final EstabelecimentoService estabelecimentoService;

    /**
     * Cria o controller.
     *
     * @param estabelecimentoService configurações do estabelecimento (nome e logo)
     */
    public AdminEstiloController(EstabelecimentoService estabelecimentoService) {
        this.estabelecimentoService = estabelecimentoService;
    }

    /**
     * Exibe todos os componentes do design system.
     *
     * @param model modelo da view
     * @return view de referência de estilo
     */
    @GetMapping
    public String exibir(Model model) {
        model.addAttribute("estabelecimento", estabelecimentoService.obter());
        return "admin/estilo";
    }
}

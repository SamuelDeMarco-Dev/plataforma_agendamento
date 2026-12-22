package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Disponibiliza atributos comuns (como o nome do administrador autenticado e os dados do
 * estabelecimento) para todas as telas do painel administrativo.
 */
@ControllerAdvice(basePackages = "com.plataforma.agendamento.web.admin")
public class AdminModelAdvice {

    private final AdminFormatador formatador;
    private final EstabelecimentoService estabelecimentoService;

    /**
     * Cria o advice do modelo administrativo.
     *
     * @param formatador utilitário de formatação
     * @param estabelecimentoService serviço de configurações do estabelecimento
     */
    public AdminModelAdvice(AdminFormatador formatador, EstabelecimentoService estabelecimentoService) {
        this.formatador = formatador;
        this.estabelecimentoService = estabelecimentoService;
    }

    /**
     * Expõe o nome amigável do usuário autenticado para o cabeçalho do painel.
     *
     * @param authentication contexto de autenticação atual
     * @return nome para exibição
     */
    @ModelAttribute("usuarioNome")
    public String usuarioNome(Authentication authentication) {
        return formatador.nomeUsuario(authentication);
    }

    /**
     * Expõe os dados do estabelecimento (nome e logo) para a navegação e telas de autenticação.
     *
     * @return configurações atuais do estabelecimento
     */
    @ModelAttribute("estabelecimento")
    public Estabelecimento estabelecimento() {
        return estabelecimentoService.obter();
    }
}

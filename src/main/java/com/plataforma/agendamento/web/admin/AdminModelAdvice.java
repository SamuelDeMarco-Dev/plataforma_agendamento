package com.plataforma.agendamento.web.admin;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Disponibiliza atributos comuns (como o nome do administrador autenticado) para todas as telas
 * do painel administrativo.
 */
@ControllerAdvice(basePackages = "com.plataforma.agendamento.web.admin")
public class AdminModelAdvice {

    private final AdminFormatador formatador;

    /**
     * Cria o advice do modelo administrativo.
     *
     * @param formatador utilitário de formatação
     */
    public AdminModelAdvice(AdminFormatador formatador) {
        this.formatador = formatador;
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
}

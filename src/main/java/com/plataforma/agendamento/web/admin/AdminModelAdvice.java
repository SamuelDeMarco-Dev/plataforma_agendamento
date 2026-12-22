package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.agendamento.NovosAgendamentosService;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Disponibiliza atributos comuns (como o nome do administrador autenticado, os dados do
 * estabelecimento e o contador de novos agendamentos) para todas as telas do painel administrativo.
 */
@ControllerAdvice(basePackages = "com.plataforma.agendamento.web.admin")
public class AdminModelAdvice {

    private final AdminFormatador formatador;
    private final EstabelecimentoService estabelecimentoService;
    private final NovosAgendamentosService novosAgendamentosService;

    /**
     * Cria o advice do modelo administrativo.
     *
     * @param formatador utilitário de formatação
     * @param estabelecimentoService serviço de configurações do estabelecimento
     * @param novosAgendamentosService serviço de contagem de novos agendamentos
     */
    public AdminModelAdvice(AdminFormatador formatador, EstabelecimentoService estabelecimentoService,
            NovosAgendamentosService novosAgendamentosService) {
        this.formatador = formatador;
        this.estabelecimentoService = estabelecimentoService;
        this.novosAgendamentosService = novosAgendamentosService;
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

    /**
     * Expõe o contador de novos agendamentos desde a última visita do administrador.
     *
     * @param request requisição HTTP (para leitura do cookie de última visita)
     * @param authentication contexto de autenticação atual
     * @return quantidade de novos agendamentos, ou {@code 0} para usuários não administradores
     */
    @ModelAttribute("novosAgendamentosCount")
    public long novosAgendamentosCount(HttpServletRequest request, Authentication authentication) {
        if (!isAdmin(authentication)) {
            return 0L;
        }
        return novosAgendamentosService.contarNovos(AdminCookieVisita.lerUltimoIdVisto(request));
    }

    private static boolean isAdmin(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}

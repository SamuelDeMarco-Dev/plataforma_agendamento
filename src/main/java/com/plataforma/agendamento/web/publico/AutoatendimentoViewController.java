package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.agendamento.AgendamentoNaoEncontradoException;
import com.plataforma.agendamento.application.agendamento.AutoatendimentoService;
import com.plataforma.agendamento.application.agendamento.AutoatendimentoService.StatusAlteracao;
import com.plataforma.agendamento.application.cliente.AgendamentoDeOutraContaException;
import com.plataforma.agendamento.application.cliente.ClienteContaService;
import com.plataforma.agendamento.application.cliente.PerfilIncompletoException;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Controller MVC da página pública de autoatendimento do cliente ({@code GET /agendamento/{token}}).
 */
@Controller
public class AutoatendimentoViewController {

    private static final int DIAS_CALENDARIO_RAPIDO = 14;

    private final AutoatendimentoService autoatendimentoService;
    private final EstabelecimentoService estabelecimentoService;
    private final ClienteContaService contaService;
    private final boolean googleConfigurado;
    private final Clock clock;

    /**
     * Cria o controller da página de autoatendimento.
     *
     * @param contaService vínculo do agendamento à conta do cliente logado
     * @param googleClientId client id do Google (exibe "Entrar com Google" quando configurado)
     * @param autoatendimentoService casos de uso de autoatendimento
     * @param estabelecimentoService configurações exibidas no cabeçalho
     * @param clock relógio no fuso do estabelecimento
     */
    public AutoatendimentoViewController(AutoatendimentoService autoatendimentoService,
            EstabelecimentoService estabelecimentoService,
            ClienteContaService contaService,
            @Value("${spring.security.oauth2.client.registration.google.client-id:}") String googleClientId,
            Clock clock) {
        this.contaService = contaService;
        this.googleConfigurado = !googleClientId.isBlank() && !"nao-configurado".equals(googleClientId);
        this.autoatendimentoService = autoatendimentoService;
        this.estabelecimentoService = estabelecimentoService;
        this.clock = clock;
    }

    /**
     * Renderiza o resumo do agendamento identificado pelo token público, permitindo cancelar ou remarcar.
     *
     * @param token token público
     * @param model modelo da view
     * @param authentication login do cliente com Google, quando houver
     * @param response resposta HTTP (definida como 404 quando o token não existe)
     * @return nome da view {@code publico/agendamento}
     */
    @GetMapping("/agendamento/{token}")
    public String exibir(@PathVariable String token, Model model, Authentication authentication,
            HttpServletResponse response) {
        model.addAttribute("estabelecimento", estabelecimentoService.obter());
        try {
            Agendamento agendamento = autoatendimentoService.buscarPorToken(token);
            StatusAlteracao alteracao = autoatendimentoService.avaliarAlteracao(agendamento);
            LocalDate hoje = LocalDate.now(clock);
            LocalDate dataInicial = agendamento.getInicio().toLocalDate().isBefore(hoje)
                    ? hoje : agendamento.getInicio().toLocalDate();

            model.addAttribute("encontrado", true);
            model.addAttribute("agendamento", AutoatendimentoResponse.de(agendamento, alteracao));
            model.addAttribute("dias", DiaOpcaoView.proximosDias(hoje, DIAS_CALENDARIO_RAPIDO));
            model.addAttribute("hoje", hoje);
            model.addAttribute("dataInicial", dataInicial);

            ClienteLogado logado = ClienteLogado.de(authentication);
            Cliente conta = logado == null ? null
                    : contaService.buscarConta(logado.subject(), logado.email()).orElse(null);
            Cliente titular = agendamento.getCliente();
            boolean naConta = conta != null && conta.getId().equals(titular.getId());
            model.addAttribute("googleConfigurado", googleConfigurado);
            model.addAttribute("clienteLogado", logado);
            model.addAttribute("naMinhaConta", naConta);
            model.addAttribute("perfilIncompleto", logado != null && conta == null);
            model.addAttribute("podeAdicionar", logado != null && !naConta && titular.getGoogleSubject() == null);
        } catch (AgendamentoNaoEncontradoException ex) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            model.addAttribute("encontrado", false);
        }
        return "publico/agendamento";
    }

    /**
     * Adiciona à conta do cliente logado o agendamento do token (prova de posse do link) e,
     * opcionalmente, os demais agendamentos do mesmo cadastro.
     *
     * @param token token público do agendamento
     * @param todos se marcado, leva também os demais agendamentos do mesmo cliente
     * @param authentication login do cliente com Google
     * @param redirect mensagens flash
     * @return redirecionamento de volta ao autoatendimento
     */
    @PostMapping("/agendamento/{token}/vincular")
    public String vincular(@PathVariable String token, @RequestParam(defaultValue = "false") boolean todos,
            Authentication authentication, RedirectAttributes redirect) {
        ClienteLogado logado = ClienteLogado.de(authentication);
        if (logado == null) {
            return "redirect:/agendamento/" + token;
        }
        try {
            int qtd = contaService.adicionarAgendamentoPorToken(logado.subject(), logado.email(), token, todos);
            redirect.addFlashAttribute("sucesso", qtd == 0 ? "Este agendamento já está na sua conta."
                    : qtd == 1 ? "Agendamento adicionado à sua conta."
                    : qtd + " agendamentos adicionados à sua conta.");
        } catch (PerfilIncompletoException | AgendamentoDeOutraContaException ex) {
            redirect.addFlashAttribute("erro", ex.getMessage());
        } catch (AgendamentoNaoEncontradoException ex) {
            return "redirect:/agendamento/" + token;
        }
        return "redirect:/agendamento/" + token;
    }
}

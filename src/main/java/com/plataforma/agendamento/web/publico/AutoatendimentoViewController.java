package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.agendamento.AgendamentoNaoEncontradoException;
import com.plataforma.agendamento.application.agendamento.AutoatendimentoService;
import com.plataforma.agendamento.application.agendamento.AutoatendimentoService.StatusAlteracao;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Controller MVC da página pública de autoatendimento do cliente ({@code GET /agendamento/{token}}).
 */
@Controller
public class AutoatendimentoViewController {

    private static final int DIAS_CALENDARIO_RAPIDO = 14;

    private final AutoatendimentoService autoatendimentoService;
    private final EstabelecimentoService estabelecimentoService;
    private final Clock clock;

    /**
     * Cria o controller da página de autoatendimento.
     *
     * @param autoatendimentoService casos de uso de autoatendimento
     * @param estabelecimentoService configurações exibidas no cabeçalho
     * @param clock relógio no fuso do estabelecimento
     */
    public AutoatendimentoViewController(AutoatendimentoService autoatendimentoService,
            EstabelecimentoService estabelecimentoService,
            Clock clock) {
        this.autoatendimentoService = autoatendimentoService;
        this.estabelecimentoService = estabelecimentoService;
        this.clock = clock;
    }

    /**
     * Renderiza o resumo do agendamento identificado pelo token público, permitindo cancelar ou remarcar.
     *
     * @param token token público
     * @param model modelo da view
     * @param response resposta HTTP (definida como 404 quando o token não existe)
     * @return nome da view {@code publico/agendamento}
     */
    @GetMapping("/agendamento/{token}")
    public String exibir(@PathVariable String token, Model model, HttpServletResponse response) {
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
        } catch (AgendamentoNaoEncontradoException ex) {
            response.setStatus(HttpStatus.NOT_FOUND.value());
            model.addAttribute("encontrado", false);
        }
        return "publico/agendamento";
    }
}

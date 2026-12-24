package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.application.ServicoNaoEncontradoException;
import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.application.agendamento.RegraAgendamentoException;
import com.plataforma.agendamento.application.cliente.ClienteContaService;
import com.plataforma.agendamento.application.disponibilidade.DisponibilidadeService;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.cliente.Cliente;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

/**
 * Controller MVC da página pública mobile-first de agendamento ({@code GET /agendar}).
 *
 * <p>Carrega serviços e profissionais ativos para renderização inicial em Thymeleaf e, quando um
 * serviço é pré-selecionado via query string, consulta os horários livres em
 * {@link DisponibilidadeService}. As interações dinâmicas consomem {@code GET /api/publico/horarios}
 * e {@code POST /api/publico/agendamentos}.</p>
 */
@Controller
public class AgendamentoPublicoViewController {

    private static final int DIAS_CALENDARIO_RAPIDO = 14;

    private final ServicoService servicoService;
    private final ProfissionalService profissionalService;
    private final DisponibilidadeService disponibilidadeService;
    private final EstabelecimentoService estabelecimentoService;
    private final ClienteContaService contaService;
    private final boolean googleConfigurado;
    private final Clock clock;

    /**
     * Cria o controller da UI pública.
     *
     * @param servicoService casos de uso de serviços
     * @param profissionalService casos de uso de profissionais
     * @param disponibilidadeService consulta de horários disponíveis
     * @param estabelecimentoService configurações exibidas no topo da página
     * @param contaService vínculo do cliente logado com o cadastro (pré-preenchimento)
     * @param googleClientId client id do Google (exibe "Entrar com Google" quando configurado)
     * @param clock relógio do sistema
     */
    public AgendamentoPublicoViewController(
            ServicoService servicoService,
            ProfissionalService profissionalService,
            DisponibilidadeService disponibilidadeService,
            EstabelecimentoService estabelecimentoService,
            ClienteContaService contaService,
            @Value("${spring.security.oauth2.client.registration.google.client-id:}") String googleClientId,
            Clock clock) {
        this.servicoService = servicoService;
        this.profissionalService = profissionalService;
        this.disponibilidadeService = disponibilidadeService;
        this.estabelecimentoService = estabelecimentoService;
        this.contaService = contaService;
        this.googleConfigurado = !googleClientId.isBlank() && !"nao-configurado".equals(googleClientId);
        this.clock = clock;
    }

    /**
     * Redireciona a raiz do site para a página pública de agendamento.
     *
     * @return redirecionamento para {@code /agendar}
     */
    @GetMapping("/")
    public String raiz() {
        return "redirect:/agendar";
    }

    /**
     * Renderiza a página pública de agendamento.
     *
     * @param servico identificador opcional de serviço pré-selecionado
     * @param profissional identificador opcional de profissional pré-selecionado
     * @param data data opcional no formato {@code yyyy-MM-dd} (padrão: hoje)
     * @param model modelo da view Thymeleaf
     * @param authentication login do cliente com Google, quando houver
     * @return nome lógico da view {@code publico/agendar}
     */
    @GetMapping("/agendar")
    public String exibir(
            @RequestParam(required = false) Long servico,
            @RequestParam(required = false) Long profissional,
            @RequestParam(required = false) String data,
            Model model,
            Authentication authentication) {
        LocalDate hoje = LocalDate.now(clock);
        LocalDate dataSelecionada = hoje;
        String erroConsulta = null;

        if (data != null && !data.isBlank()) {
            try {
                dataSelecionada = LocalDate.parse(data.trim());
            } catch (DateTimeParseException ex) {
                erroConsulta = "Data inválida informada. Exibindo a data de hoje.";
            }
        }

        List<ServicoPublicoView> servicos = servicoService.listar().stream()
                .filter(Servico::isAtivo)
                .sorted(Comparator.comparing(Servico::getNome, String.CASE_INSENSITIVE_ORDER))
                .map(ServicoPublicoView::de)
                .toList();

        List<ProfissionalPublicoView> profissionais = ProfissionalPublicoView.ativos(profissionalService.listar());

        List<HorarioDisponivelResponse> horarios = List.of();
        if (servico != null) {
            try {
                horarios = disponibilidadeService.listar(servico, profissional, dataSelecionada).stream()
                        .map(HorarioDisponivelResponse::de)
                        .toList();
            } catch (ServicoNaoEncontradoException | RegraAgendamentoException ex) {
                erroConsulta = ex.getMessage();
            } catch (ResponseStatusException ex) {
                erroConsulta = ex.getReason() != null ? ex.getReason() : "Não foi possível consultar os horários.";
            }
        }

        ClienteLogado logado = ClienteLogado.de(authentication);
        Cliente cadastro = logado == null ? null
                : contaService.buscarConta(logado.subject(), logado.email()).orElse(null);
        model.addAttribute("googleConfigurado", googleConfigurado);
        model.addAttribute("clienteLogado", logado);
        model.addAttribute("clienteNome", cadastro != null ? cadastro.getNome()
                : logado != null ? logado.nome() : null);
        model.addAttribute("clienteWhatsapp", cadastro != null ? cadastro.getTelefone() : null);
        model.addAttribute("estabelecimento", estabelecimentoService.obter());
        model.addAttribute("servicos", servicos);
        model.addAttribute("profissionais", profissionais);
        model.addAttribute("dias", DiaOpcaoView.proximosDias(hoje, DIAS_CALENDARIO_RAPIDO));
        model.addAttribute("hoje", hoje);
        model.addAttribute("dataSelecionada", dataSelecionada);
        model.addAttribute("servicoSelecionadoId", servico);
        model.addAttribute("profissionalSelecionadoId", profissional);
        model.addAttribute("horarios", horarios);
        model.addAttribute("erroConsulta", erroConsulta);
        return "publico/agendar";
    }
}

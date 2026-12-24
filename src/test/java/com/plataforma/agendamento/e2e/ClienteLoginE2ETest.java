package com.plataforma.agendamento.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Route;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * E2E do login do cliente com Google (mock) em {@code /agendar}: entra, informa o WhatsApp uma vez e
 * agenda de novo sem digitar dados; acompanha em "Meus agendamentos"; nunca acessa o painel.
 */
class ClienteLoginE2ETest extends BaseE2ETest {

    private void capturar(Page pagina, String nome) {
        String pasta = System.getProperty("agenda.capturas");
        if (pasta != null && !pasta.isBlank()) {
            pagina.screenshot(new Page.ScreenshotOptions().setPath(Path.of(pasta, nome)).setFullPage(true));
        }
    }

    /**
     * Executa {@code /cliente/entrar} no servidor (que marca a sessão como login de cliente) e troca o
     * redirecionamento para o Google pelo endpoint mock, já que redirecionamentos do servidor não
     * passam pelo roteamento do navegador.
     */
    private void interceptarEntradaCliente(String email, String nome) {
        String destino = url(MockGoogleSsoTestConfig.ROTA_MOCK_LOGIN + "?email=" + email
                + "&nome=" + nome.replace(" ", "%20"));
        page.route("**/cliente/entrar**", route -> {
            APIResponse resposta = route.fetch(new Route.FetchOptions().setMaxRedirects(0));
            Map<String, String> cabecalhos = new HashMap<>(resposta.headers());
            cabecalhos.put("location", destino);
            route.fulfill(new Route.FulfillOptions().setResponse(resposta).setHeaders(cabecalhos));
        });
    }

    private void agendarHorario(Servico servico, LocalDate dia, String hora) {
        page.locator(".service-card[data-servico-id='" + servico.getId() + "']").click();
        page.locator(".day-pill[data-dia='" + dia + "']").click();
        page.locator(".slot-tile").filter(new Locator.FilterOptions().setHasText(hora)).click();
    }

    @Test
    void clienteEntraComGoogleInformaWhatsappUmaVezEAgendaSemDigitarDeNovo() {
        Servico manicure = servicoService.criar("Manicure Completa", null, 60, new BigDecimal("65.00"), true);
        ProfissionalResponse ana = profissionalService.criar(
                new ProfissionalRequest("Ana Paula", "ana.login.e2e@studio.com", true, Set.of(manicure.getId())));
        LocalDate dia = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(3);
        profissionalService.adicionarHorario(
                ana.id(), new HorarioRequest(dia.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(13, 0)));

        // Sem login /agendar continua funcionando e oferece o botão do Google
        page.navigate(url("/agendar"));
        assertThat(page.locator("#btn-entrar-google-topo")).isVisible();
        assertThat(page.locator("#btn-entrar-google-confirmacao")).isVisible();
        capturar(page, "agendar-login-google.png");

        // Entra pelo botão real (OAuth interceptado pelo mock) e volta para /agendar
        interceptarEntradaCliente("maria.cliente@gmail.com", "Maria Cliente");
        page.locator("#btn-entrar-google-topo").click();
        page.waitForURL("**/agendar");
        assertThat(page.locator("#link-meus-agendamentos")).isVisible();
        assertThat(page.locator("#input-nome")).hasValue("Maria Cliente");
        assertThat(page.locator("#input-whatsapp")).hasValue("");

        // Primeiro agendamento: WhatsApp informado uma única vez
        agendarHorario(manicure, dia, "09:00");
        page.locator("#input-whatsapp").fill("11987654321");
        page.locator("#btn-confirmar").click();
        assertThat(page.locator("#confirmacao-widget")).isVisible();

        // Segundo agendamento: dados já preenchidos, só confirma
        page.navigate(url("/agendar"));
        assertThat(page.locator("#input-nome")).hasValue("Maria Cliente");
        assertThat(page.locator("#input-whatsapp")).hasValue("(11) 98765-4321");
        capturar(page, "agendar-logado.png");
        agendarHorario(manicure, dia, "10:00");
        page.locator("#btn-confirmar").click();
        assertThat(page.locator("#confirmacao-widget")).isVisible();

        List<Cliente> clientes = clienteRepository.findAll();
        Assertions.assertThat(clientes).hasSize(1);
        Assertions.assertThat(clientes.get(0).getEmail()).isEqualTo("maria.cliente@gmail.com");
        Assertions.assertThat(clientes.get(0).getTelefone()).isEqualTo("+5511987654321");
        Assertions.assertThat(agendamentoRepository.count()).isEqualTo(2);

        // Meus agendamentos lista os dois e leva ao autoatendimento por token
        page.locator("#link-meus-agendamentos").click();
        page.waitForURL("**/meus-agendamentos");
        assertThat(page.locator("[data-lista='proximo']")).hasCount(2);
        capturar(page, "meus-agendamentos.png");
        page.locator("[data-lista='proximo'] a").first().click();
        page.waitForURL("**/agendamento/**");

        // Login de cliente nunca abre o painel
        page.navigate(url("/admin"));
        assertThat(page.locator("body")).containsText("Acesso negado");

        // Sair volta para /agendar sem sessão
        page.navigate(url("/meus-agendamentos"));
        page.locator("#btn-sair").click();
        page.waitForURL("**/agendar");
        assertThat(page.locator("#btn-entrar-google-topo")).isVisible();
    }

    @Test
    void clienteLogadoNaoViraDonoDoPainelPeloLoginDeAgendar() {
        interceptarEntradaCliente("primeiro.cliente@gmail.com", "Primeiro Cliente");
        page.navigate(url("/agendar"));
        page.locator("#btn-entrar-google-topo").click();
        page.waitForURL("**/agendar");

        Assertions.assertThat(usuarioRepository.count()).isZero();
    }
}

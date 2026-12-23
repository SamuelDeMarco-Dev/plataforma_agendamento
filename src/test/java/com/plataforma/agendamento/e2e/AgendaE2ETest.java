package com.plataforma.agendamento.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * E2E da visão de agenda ({@code /admin/agenda}): abrir, ver o card, mudar o status e criar a partir de
 * um horário vazio. Com {@code -Dagenda.capturas=<pasta>} grava capturas de tela para a documentação.
 */
class AgendaE2ETest extends BaseE2ETest {

    private static final ZoneId ZONA = ZoneId.of("America/Sao_Paulo");

    private LocalDate amanha;
    private ProfissionalResponse ana;
    private Agendamento agendamento;

    private void preparar() {
        Servico servico = servicoService.criar("Esmaltação em Gel", null, 60, new BigDecimal("90.00"), true);
        ana = profissionalService.criar(
                new ProfissionalRequest("Ana Paula", "ana.agenda.e2e@studio.com", true, Set.of(servico.getId())));
        ProfissionalResponse bia = profissionalService.criar(
                new ProfissionalRequest("Bia Souza", "bia.agenda.e2e@studio.com", true, Set.of(servico.getId())));
        amanha = LocalDate.now(ZONA).plusDays(1);
        for (ProfissionalResponse p : new ProfissionalResponse[] {ana, bia}) {
            profissionalService.adicionarHorario(p.id(),
                    new HorarioRequest(amanha.getDayOfWeek(), LocalTime.of(8, 0), LocalTime.of(18, 0)));
        }
        agendamento = agendamentoService.criarPublico("Fernanda Costa", "+5511998887766",
                ana.id(), servico.getId(), amanha.atTime(10, 0));
        agendamentoService.criarPublico("Marina Lopes", "+5511997776655",
                bia.id(), servico.getId(), amanha.atTime(10, 0));
        agendamentoService.criarPublico("Paula Reis", "+5511996665544",
                bia.id(), servico.getId(), amanha.atTime(14, 0));
        bloqueioService.criar(bia.id(), amanha.atTime(12, 0), amanha.atTime(13, 0), "Almoço");
    }

    private void capturar(Page pagina, String nome) {
        String pasta = System.getProperty("agenda.capturas");
        if (pasta != null && !pasta.isBlank()) {
            pagina.screenshot(new Page.ScreenshotOptions().setPath(Path.of(pasta, nome)).setFullPage(true));
        }
    }

    @Test
    void abreAgendaVeCardMudaStatusECriaPeloHorarioVazio() {
        preparar();
        autenticarViaTelaLogin(page, "admin@ex.com", "Clara Admin");

        // menu: Agenda é a primeira opção depois do dashboard
        assertThat(page.locator(".admin-nav-link").nth(1)).containsText("Agenda");
        page.locator(".admin-nav-link").nth(1).click();
        page.waitForURL("**/admin/agenda");
        page.locator("#ag-data").fill(amanha.toString());
        assertThat(page.locator(".ag-cab-col")).hasCount(2);
        assertThat(page.locator(".ag-card")).hasCount(3);
        assertThat(page.locator(".ag-bloqueio")).hasCount(1);
        assertThat(page.locator(".ag-fora").first()).isVisible();
        capturar(page, "admin-agenda-dia.png");

        // card -> detalhes -> concluir
        page.locator(".ag-card[data-id='" + agendamento.getId() + "']").click();
        assertThat(page.locator("#ag-modal")).isVisible();
        assertThat(page.locator("#ag-modal")).containsText("Fernanda Costa");
        assertThat(page.locator("#ag-modal")).containsText("Esmaltação em Gel");
        assertThat(page.locator("#ag-modal a[href^='https://wa.me/']")).hasCount(2);
        capturar(page, "admin-agenda-detalhes.png");
        page.locator("#ag-modal button", new Page.LocatorOptions().setHasText("Concluir")).click();
        page.waitForURL("**/admin/agenda");
        assertThat(page.locator(".ds-alerta-sucesso")).containsText("concluído");
        assertThat(page.locator(".ag-card[data-id='" + agendamento.getId() + "']")).hasClass(
                java.util.regex.Pattern.compile(".*ag-st-CONCLUIDO.*"));

        // filtro de cancelados
        page.locator(".ag-card[data-id='" + agendamento.getId() + "']").click();
        page.locator("#ag-modal-fechar").click();

        // visão semanal com filtro de profissional
        page.locator("[data-visao='semana']").click();
        assertThat(page.locator(".ag-cab-col")).hasCount(7);
        page.locator("#ag-prof").selectOption(String.valueOf(ana.id()));
        assertThat(page.locator(".ag-card")).hasCount(1);
        capturar(page, "admin-agenda-semana.png");
        page.locator("[data-visao='dia']").click();

        // horário vazio -> cadastro rápido preenchido
        page.locator(".ag-coluna[data-prof='" + ana.id() + "']").click(
                new com.microsoft.playwright.Locator.ClickOptions().setPosition(40, 28 * 2 * 4 + 5));
        page.waitForURL("**/admin/agendamentos?**");
        assertThat(page.locator("#inicio")).hasValue(amanha + "T11:00");
        assertThat(page.locator("#profissionalId")).hasValue(String.valueOf(ana.id()));
    }

    @Test
    void celularMostraUmProfissionalPorVezComAbas() {
        preparar();
        try (BrowserContext mobile = criarContexto(390, 844)) {
            Page pagina = criarPagina(mobile);
            autenticarViaTelaLogin(pagina, "admin@ex.com", "Clara Admin");
            pagina.navigate(url("/admin/agenda?data=" + amanha));
            assertThat(pagina.locator(".ag-aba")).hasCount(2);
            assertThat(pagina.locator(".ag-cab-col")).hasCount(1);
            assertThat(pagina.locator(".ag-card")).hasCount(1);
            pagina.locator(".ag-aba").nth(1).click();
            assertThat(pagina.locator(".ag-card")).hasCount(2);
            assertThat(pagina.locator(".ag-card").last()).containsText("Paula Reis");
            capturar(pagina, "admin-agenda-mobile.png");
        }
    }
}

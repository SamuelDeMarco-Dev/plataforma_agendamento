package com.plataforma.agendamento.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Testes E2E com Playwright cobrindo a página pública mobile-first de agendamento ({@code /agendar}).
 */
class AgendamentoPublicoE2ETest extends BaseE2ETest {

    @Test
    void fluxoPublicoCompletoMobileCriaAgendamentoERemoveSlotDisponivel() {
        estabelecimentoService.atualizar(
                "Studio Lumière",
                "Beleza, unhas e cuidados estéticos com hora marcada.",
                "Rua das Flores, 240 — Centro",
                "(11) 99999-8888",
                null,
                "America/Sao_Paulo",
                "#7b3f61");

        Servico manicure = servicoService.criar(
                "Manicure Completa", "Cutilagem e esmaltação tradicional", 60, new BigDecimal("65.00"), true);
        ProfissionalResponse ana = profissionalService.criar(
                new ProfissionalRequest("Ana Paula", "ana.e2e@studio.com", true, Set.of(manicure.getId())));
        LocalDate amanha = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(1);
        profissionalService.adicionarHorario(
                ana.id(), new HorarioRequest(amanha.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(12, 0)));

        try (BrowserContext mobileContext = criarContexto(390, 844)) {
            Page mobilePage = criarPagina(mobileContext);
            mobilePage.navigate(url("/agendar"));

            assertThat(mobilePage.locator("body")).hasAttribute("style", java.util.regex.Pattern.compile(
                    ".*--cor-destaque:#7b3f61.*"));
            assertThat(mobilePage.locator(".agendar-brand-name")).hasText("Studio Lumière");
            assertThat(mobilePage.locator(".agendar-brand-address")).containsText("Rua das Flores, 240");
            assertThat(mobilePage.locator("#titulo-agendar")).hasText("Agende seu horário");
            assertThat(mobilePage.locator("#btn-confirmar")).isDisabled();

            mobilePage.locator(".service-card[data-servico-id='" + manicure.getId() + "']").click();
            mobilePage.locator(".day-pill[data-dia='" + amanha + "']").click();

            Locator slot09 = mobilePage.locator(".slot-tile").filter(new Locator.FilterOptions().setHasText("09:00"));
            assertThat(slot09).isVisible();
            slot09.click();

            assertThat(mobilePage.locator("#resumo-servico")).containsText("Manicure Completa");
            assertThat(mobilePage.locator("#resumo-profissional")).hasText("Ana Paula");
            assertThat(mobilePage.locator("#resumo-horario")).containsText("09:00");
            assertThat(mobilePage.locator("#resumo-preco")).containsText("65,00");
            assertThat(mobilePage.locator("#btn-confirmar")).isEnabled();

            mobilePage.locator("#input-nome").fill("Maria Silva");
            mobilePage.locator("#input-whatsapp").fill("11987654321");
            assertThat(mobilePage.locator("#input-whatsapp")).hasValue("(11) 98765-4321");

            mobilePage.locator("#btn-confirmar").click();

            assertThat(mobilePage.locator("#confirmacao-widget")).isVisible();
            assertThat(mobilePage.locator("#confirmacao-titulo")).hasText("Agendamento confirmado!");
            assertThat(mobilePage.locator("#conf-codigo")).containsText("#");
            assertThat(mobilePage.locator("#conf-servico")).hasText("Manicure Completa");
            assertThat(mobilePage.locator("#conf-profissional")).hasText("Ana Paula");
            assertThat(mobilePage.locator("#conf-horario")).containsText("09:00");
            assertThat(mobilePage.locator("#conf-endereco")).containsText("Rua das Flores, 240");
            assertThat(mobilePage.locator("#conf-cliente")).hasText("Maria Silva");
            assertThat(mobilePage.locator("#conf-whatsapp")).hasText("+55 (11) 98765-4321");
            assertThat(mobilePage.locator("#btn-confirmacao-whatsapp")).isVisible();
            assertThat(mobilePage.locator("#btn-confirmacao-whatsapp")).hasAttribute(
                    "href", java.util.regex.Pattern.compile("^https://wa\\.me/5511999998888\\?text=.*Manicure.*"));

            List<Agendamento> agendamentos = agendamentoRepository.findAll();
            Assertions.assertThat(agendamentos).hasSize(1);
            Agendamento salvo = agendamentos.get(0);
            Assertions.assertThat(salvo.getStatus()).isEqualTo(StatusAgendamento.AGENDADO);
            Assertions.assertThat(salvo.getInicio()).isEqualTo(LocalDateTime.of(amanha, LocalTime.of(9, 0)));
            Assertions.assertThat(salvo.getFim()).isEqualTo(LocalDateTime.of(amanha, LocalTime.of(10, 0)));

            List<Cliente> clientes = clienteRepository.findAll();
            Assertions.assertThat(clientes).hasSize(1);
            Assertions.assertThat(clientes.get(0).getEmail()).isNull();
            Assertions.assertThat(clientes.get(0).getTelefone()).isEqualTo("+5511987654321");

            mobilePage.locator("#btn-novo-agendamento").click();
            assertThat(mobilePage.locator("#fluxo-agendamento")).isVisible();
            assertThat(mobilePage.locator(".slot-tile")
                    .filter(new Locator.FilterOptions().setHasText("10:00"))).isVisible();
            assertThat(mobilePage.locator(".slot-tile")
                    .filter(new Locator.FilterOptions().setHasText("09:00"))).hasCount(0);
        }
    }

    @Test
    void filtragemDeProfissionaisPorServicoEValidacaoDeFormulario() {
        Servico manicure = servicoService.criar("Manicure", null, 30, new BigDecimal("50.00"), true);
        Servico pedicure = servicoService.criar("Pedicure", null, 60, new BigDecimal("80.00"), true);

        ProfissionalResponse ana = profissionalService.criar(new ProfissionalRequest(
                "Ana Paula", "ana.filtro@studio.com", true, Set.of(manicure.getId(), pedicure.getId())));
        ProfissionalResponse carla = profissionalService.criar(new ProfissionalRequest(
                "Carla Souza", "carla.filtro@studio.com", true, Set.of(manicure.getId())));

        LocalDate amanha = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(1);
        profissionalService.adicionarHorario(
                ana.id(), new HorarioRequest(amanha.getDayOfWeek(), LocalTime.of(10, 0), LocalTime.of(12, 0)));
        profissionalService.adicionarHorario(
                carla.id(), new HorarioRequest(amanha.getDayOfWeek(), LocalTime.of(10, 0), LocalTime.of(12, 0)));

        page.navigate(url("/agendar"));

        page.locator(".service-card[data-servico-id='" + pedicure.getId() + "']").click();
        assertThat(page.locator(".prof-chip[data-profissional-id='" + ana.id() + "']")).isVisible();
        assertThat(page.locator(".prof-chip[data-profissional-id='" + carla.id() + "']")).isHidden();

        page.locator(".service-card[data-servico-id='" + manicure.getId() + "']").click();
        assertThat(page.locator(".prof-chip[data-profissional-id='" + carla.id() + "']")).isVisible();

        page.locator(".prof-chip[data-profissional-id='" + carla.id() + "']").click();
        page.locator(".day-pill[data-dia='" + amanha + "']").click();

        Locator slot10 = page.locator(".slot-tile").filter(new Locator.FilterOptions().setHasText("10:00"));
        assertThat(slot10).isVisible();
        slot10.click();

        page.locator("#input-nome").fill("Julia Mendes");
        page.locator("#input-whatsapp").fill("110000");
        page.locator("#btn-confirmar").click();

        assertThat(page.locator("#erro-whatsapp")).isVisible();
        assertThat(page.locator("#erro-whatsapp")).containsText("WhatsApp válido");
        assertThat(page.locator("#input-whatsapp")).hasAttribute("aria-invalid", "true");
        assertThat(page.locator("#input-whatsapp")).isFocused();
        assertThat(page.locator("#confirmacao-widget")).isHidden();
        Assertions.assertThat(agendamentoRepository.count()).isZero();
    }

    @Test
    void conflitoEmTempoRealExibeAlertaEAtualizaHorarios() {
        Servico servico = servicoService.criar("Esmaltação em Gel", null, 60, new BigDecimal("95.00"), true);
        ProfissionalResponse ana = profissionalService.criar(
                new ProfissionalRequest("Ana Paula", "ana.conflito@studio.com", true, Set.of(servico.getId())));
        LocalDate amanha = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(1);
        profissionalService.adicionarHorario(
                ana.id(), new HorarioRequest(amanha.getDayOfWeek(), LocalTime.of(14, 0), LocalTime.of(16, 0)));

        page.navigate(url("/agendar"));
        page.locator(".service-card[data-servico-id='" + servico.getId() + "']").click();
        page.locator(".day-pill[data-dia='" + amanha + "']").click();

        Locator slot14 = page.locator(".slot-tile").filter(new Locator.FilterOptions().setHasText("14:00"));
        assertThat(slot14).isVisible();
        slot14.click();

        page.locator("#input-nome").fill("Patrícia Alves");
        page.locator("#input-whatsapp").fill("11988887777");

        // Simula outra cliente ocupando o mesmo horário antes da confirmação
        agendamentoService.criarPublico(
                "Cliente Concorrente", "+5511966665555", ana.id(), servico.getId(),
                LocalDateTime.of(amanha, LocalTime.of(14, 0)));

        page.locator("#btn-confirmar").click();

        assertThat(page.locator("#form-erro")).isVisible();
        assertThat(page.locator("#form-erro")).containsText("Atualizamos os horários livres");
        assertThat(page.locator(".slot-tile")
                .filter(new Locator.FilterOptions().setHasText("14:00"))).hasCount(0);
        assertThat(page.locator(".slot-tile")
                .filter(new Locator.FilterOptions().setHasText("15:00"))).isVisible();
    }
}

package com.plataforma.agendamento.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.Locator;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;
import java.util.regex.Pattern;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Testes E2E com Playwright cobrindo o autoatendimento do cliente ({@code /agendamento/{token}}):
 * link na confirmação de {@code /agendar}, remarcação, cancelamento, antecedência mínima e token inválido.
 */
class AutoatendimentoE2ETest extends BaseE2ETest {

    @Autowired
    private Clock clock;

    @Test
    void clienteAgendaRecebeLinkRemarcaECancelaPeloAutoatendimento() {
        estabelecimentoService.atualizar("Studio Lumière", null, "Rua das Flores, 240",
                "(11) 99999-8888", null, "America/Sao_Paulo", null);
        estabelecimentoService.atualizarAntecedenciaMinima(2);

        Servico manicure = servicoService.criar("Manicure Completa", null, 60, new BigDecimal("65.00"), true);
        ProfissionalResponse ana = profissionalService.criar(
                new ProfissionalRequest("Ana Paula", "ana.auto.e2e@studio.com", true, Set.of(manicure.getId())));
        LocalDate amanha = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(2);
        profissionalService.adicionarHorario(
                ana.id(), new HorarioRequest(amanha.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(13, 0)));

        // 1. Cliente agenda em /agendar e recebe o link /agendamento/{token}
        page.navigate(url("/agendar"));
        page.locator(".service-card[data-servico-id='" + manicure.getId() + "']").click();
        page.locator(".day-pill[data-dia='" + amanha + "']").click();
        page.locator(".slot-tile").filter(new Locator.FilterOptions().setHasText("09:00")).click();
        page.locator("#input-nome").fill("Maria Silva");
        page.locator("#input-whatsapp").fill("11987654321");
        page.locator("#btn-confirmar").click();

        assertThat(page.locator("#confirmacao-widget")).isVisible();
        assertThat(page.locator("#conf-autoatendimento-box")).isVisible();

        Agendamento salvo = agendamentoRepository.findAll().get(0);
        String token = salvo.getTokenPublico();
        assertThat(page.locator("#conf-link-autoatendimento")).containsText("/agendamento/" + token);
        assertThat(page.locator("#btn-confirmacao-whatsapp")).hasAttribute(
                "href", Pattern.compile(".*agendamento.*" + token + ".*"));

        // 2. Abre a página de autoatendimento pelo botão na confirmação
        page.locator("#btn-gerenciar-agendamento").click();
        page.waitForURL("**/agendamento/" + token);

        assertThat(page.locator("#titulo-meu-agendamento")).hasText("Seu agendamento");
        assertThat(page.locator("#ag-servico")).containsText("Manicure Completa");
        assertThat(page.locator("#ag-horario")).containsText("09:00");
        assertThat(page.locator("#ag-status-badge")).hasText("Agendado");

        // 3. Remarca para 11:00
        page.locator("#btn-abrir-remarcar").click();
        assertThat(page.locator("#painel-remarcar")).isVisible();
        Locator slot11 = page.locator("#remarcar-horarios .slot-tile")
                .filter(new Locator.FilterOptions().setHasText("11:00"));
        assertThat(slot11).isVisible();
        slot11.click();
        page.locator("#btn-confirmar-remarcar").click();

        assertThat(page.locator("#ag-feedback-sucesso")).isVisible();
        assertThat(page.locator("#ag-feedback-sucesso")).containsText("11:00");
        assertThat(page.locator("#ag-horario")).containsText("11:00");

        Agendamento aposRemarcar = agendamentoRepository.findById(salvo.getId()).orElseThrow();
        Assertions.assertThat(aposRemarcar.getInicio()).isEqualTo(LocalDateTime.of(amanha, LocalTime.of(11, 0)));

        // 4. Cancela o agendamento
        page.locator("#btn-abrir-cancelar").click();
        assertThat(page.locator("#painel-cancelar")).isVisible();
        page.locator("#btn-confirmar-cancelar").click();

        assertThat(page.locator("#ag-feedback-sucesso")).containsText("cancelado com sucesso");
        assertThat(page.locator("#ag-status-badge")).hasText("Cancelado");
        assertThat(page.locator("#ag-acoes-principais")).isHidden();
        assertThat(page.locator("#ag-acoes-finalizado")).isVisible();

        Agendamento aposCancelar = agendamentoRepository.findById(salvo.getId()).orElseThrow();
        Assertions.assertThat(aposCancelar.getStatus()).isEqualTo(StatusAgendamento.CANCELADO);
    }

    @Test
    void bloqueiaAlteracaoDentroDaAntecedenciaMinimaEExibe404ParaTokenInvalido() {
        estabelecimentoService.atualizarAntecedenciaMinima(4);
        Servico servico = servicoService.criar("Pedicure", null, 45, new BigDecimal("60.00"), true);
        ProfissionalResponse profResp = profissionalService.criar(
                new ProfissionalRequest("Bia", "bia.e2e@studio.com", true, Set.of(servico.getId())));
        Profissional prof = profissionalRepository.findById(profResp.id()).orElseThrow();
        Cliente cliente = clienteRepository.save(new Cliente("Clara", null, "+5511977776666"));

        Agendamento proximo = agendamentoRepository.save(
                new Agendamento(cliente, prof, servico, LocalDateTime.now(clock).plusHours(1)));

        page.navigate(url("/agendamento/" + proximo.getTokenPublico()));
        assertThat(page.locator("#ag-bloqueio")).isVisible();
        assertThat(page.locator("#ag-bloqueio")).containsText("4 horas");
        assertThat(page.locator("#ag-acoes-principais")).isHidden();

        page.navigate(url("/agendamento/token-invalido-nao-existe"));
        assertThat(page.locator("#titulo-nao-encontrado")).hasText("Agendamento não encontrado");
    }
}

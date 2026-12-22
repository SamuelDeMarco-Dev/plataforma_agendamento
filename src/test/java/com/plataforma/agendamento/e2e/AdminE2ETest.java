package com.plataforma.agendamento.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Testes E2E com Playwright cobrindo login Google SSO mockado, controle de acesso e telas
 * administrativas ({@code /login}, {@code /acesso-negado} e {@code /admin/**}).
 */
class AdminE2ETest extends BaseE2ETest {

    private static final DateTimeFormatter ISO_LOCAL_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    @Test
    void loginGoogleMockProtecaoDeRotasAcessoNegadoELogout() {
        // 1. Sem autenticação: /admin redireciona para /login
        page.navigate(url("/admin"));
        page.waitForURL("**/login");
        assertThat(page.locator("h1")).hasText("Painel Administrativo");
        assertThat(page.locator("a.btn-google")).containsText("Entrar com Google");

        // 2. E-mail não verificado no Google -> /login?error
        interceptarLoginGoogle(page, "admin@ex.com", "Admin Não Verificado", false);
        page.locator("a.btn-google").click();
        page.waitForURL("**/login?error");
        assertThat(page.locator(".ds-alerta-erro")).containsText("Não foi possível concluir o login");

        // 3. Com um dono já registrado, usuário sem papel ADMIN -> 403 /acesso-negado e logout com CSRF
        usuarioRepository.save(new com.plataforma.agendamento.domain.usuario.Usuario(
                "dono@ex.com", "Dono", Papel.ADMIN));
        try (BrowserContext clienteContext = criarContexto(1280, 900)) {
            Page clientePage = criarPagina(clienteContext);
            interceptarLoginGoogle(clientePage, "cliente@ex.com", "Cliente Comum", true);
            clientePage.navigate(url("/login"));
            clientePage.locator("a.btn-google").click();

            assertThat(clientePage.locator(".ds-badge-erro")).containsText("403");
            assertThat(clientePage.locator("h1")).hasText("Permissão necessária");
            Assertions.assertThat(usuarioRepository.findByEmail("cliente@ex.com"))
                    .get()
                    .extracting(u -> u.getPapel())
                    .isEqualTo(Papel.CLIENTE);

            clientePage.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Sair e trocar de conta"))
                    .click();
            clientePage.waitForURL("**/login?logout");
            assertThat(clientePage.locator(".admin-alerta-info")).containsText("Sessão encerrada com segurança");
        }

        // 4. Administrador válido (admin@ex.com) entra no painel e pode sair
        autenticarViaTelaLogin(page, "admin@ex.com", "Clara Admin");
        assertThat(page.locator("h1.admin-title")).hasText("Visão Geral");
        assertThat(page.locator(".admin-user-name")).hasText("Clara Admin");
        // No desktop, a navegação fica lateral à esquerda do conteúdo principal
        Assertions.assertThat(page.locator(".admin-sidebar").boundingBox().x)
                .isLessThan(page.locator("main.admin-main").boundingBox().x);
        Assertions.assertThat(usuarioRepository.findByEmail("admin@ex.com"))
                .get()
                .extracting(u -> u.getPapel())
                .isEqualTo(Papel.ADMIN);

        // Já autenticado como ADMIN, /login redireciona automaticamente para /admin
        page.navigate(url("/login"));
        page.waitForURL("**/admin");

        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Sair")).click();
        page.waitForURL("**/login?logout");
        assertThat(page.locator(".admin-alerta-info")).containsText("Sessão encerrada com segurança");

        // Após logout, /admin volta a exigir login
        page.navigate(url("/admin"));
        page.waitForURL("**/login");
    }

    @Test
    void fluxoCompletoAdminServicosProfissionaisHorariosBloqueiosEAgendamentos() {
        autenticarViaTelaLogin(page, "admin@ex.com", "Clara Admin");
        LocalDate amanha = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(1);

        // 1. Serviços: cadastrar e editar valor
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Serviços")).click();
        page.waitForURL("**/admin/servicos");
        assertThat(page.locator(".admin-empty-ilustracao svg")).isVisible();

        page.locator("#nome").fill("Pedicure Spa");
        page.locator("#descricao").fill("Esfoliação, hidratação e esmaltação");
        page.locator("#duracaoMinutos").fill("45");
        page.locator("#preco").fill("80.00");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cadastrar serviço")).click();

        assertThat(page.locator(".ds-alerta-sucesso")).containsText("Serviço cadastrado com sucesso");
        assertThat(page.locator("table.ds-tabela")).containsText("Pedicure Spa");

        page.locator("table.ds-tabela a", new Page.LocatorOptions().setHasText("Editar")).first().click();
        page.locator("#preco").fill("85.00");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Salvar alterações")).click();

        assertThat(page.locator(".ds-alerta-sucesso")).containsText("Serviço atualizado com sucesso");
        assertThat(page.locator("table.ds-tabela")).containsText("85,00");

        // 2. Profissionais: cadastrar associada ao serviço e adicionar faixa semanal
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Profissionais")).click();
        page.waitForURL("**/admin/profissionais");

        page.locator("#nome").fill("Beatriz Costa");
        page.locator("#email").fill("beatriz@studio.com");
        page.locator(".admin-check-chip", new Page.LocatorOptions().setHasText("Pedicure Spa"))
                .locator("input[type='checkbox']").check();
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cadastrar profissional")).click();

        assertThat(page.locator(".ds-alerta-sucesso")).containsText("Profissional cadastrado");
        assertThat(page.locator("table.ds-tabela")).containsText("Beatriz Costa");

        page.locator("table.ds-tabela a", new Page.LocatorOptions().setHasText("Horários de atendimento"))
                .first().click();
        page.waitForURL("**/horarios");

        page.locator("input[name='dias']").all().forEach(c -> c.uncheck());
        page.locator("input[name='dias'][value='" + amanha.getDayOfWeek().name() + "']").check();
        page.locator("#inicio").fill("09:00");
        page.locator("#fim").fill("18:00");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Adicionar horário")).click();

        assertThat(page.locator(".admin-list")).containsText("09:00 às 18:00");

        // 3. Bloqueios: cadastrar intervalo de almoço
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Bloqueios")).click();
        page.waitForURL("**/admin/bloqueios");

        page.locator("#inicio").fill(amanha.atTime(12, 0).format(ISO_LOCAL_MIN));
        page.locator("#fim").fill(amanha.atTime(13, 0).format(ISO_LOCAL_MIN));
        page.locator("#motivo").fill("Intervalo de almoço");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cadastrar bloqueio")).click();

        assertThat(page.locator("table.ds-tabela")).containsText("Intervalo de almoço");

        // 4. Agendamentos: cadastrar cliente rápido, criar agendamento e concluir
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Agendamentos")).click();
        page.waitForURL("**/admin/agendamentos");

        page.locator("details.admin-disclosure summary").click();
        page.locator("#cliNome").fill("Joana Lima");
        page.locator("#cliEmail").fill("joana.e2e@email.com");
        page.locator("#cliTelefone").fill("+5511999991111");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Salvar cliente")).click();
        assertThat(page.locator(".ds-alerta-sucesso")).containsText("Cliente cadastrado com sucesso");

        Long clienteId = clienteRepository.findAll().get(0).getId();
        Long profissionalId = profissionalRepository.findAll().get(0).getId();
        Long servicoId = servicoRepository.findAll().get(0).getId();

        page.locator("#clienteId").selectOption(String.valueOf(clienteId));
        page.locator("#profissionalId").selectOption(String.valueOf(profissionalId));
        page.locator("#servicoId").selectOption(String.valueOf(servicoId));
        page.locator("#inicio").fill(amanha.atTime(10, 0).format(ISO_LOCAL_MIN));
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Agendar horário")).click();

        assertThat(page.locator(".ds-alerta-sucesso")).containsText("Agendamento criado com sucesso");
        Locator linhaAgendamento = page.locator("table.ds-tabela tbody tr")
                .filter(new Locator.FilterOptions().setHasText("Joana Lima"));
        assertThat(linhaAgendamento).containsText("Agendado");

        linhaAgendamento.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Concluir")).click();
        assertThat(page.locator(".ds-alerta-sucesso")).containsText("Agendamento marcado como concluído");
        assertThat(page.locator("table.ds-tabela tbody tr")
                .filter(new Locator.FilterOptions().setHasText("Joana Lima"))).containsText("Concluído");

        List<Agendamento> agendamentos = agendamentoRepository.findAll();
        Assertions.assertThat(agendamentos).hasSize(1);
        Assertions.assertThat(agendamentos.get(0).getStatus()).isEqualTo(StatusAgendamento.CONCLUIDO);

        // 5. Dashboard reflete operação e bloqueios cadastrados
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Visão Geral")).click();
        page.waitForURL("**/admin");
        assertThat(page.locator(".admin-grid")).containsText("1/1");
        assertThat(page.locator(".admin-grid")).containsText("Intervalo de almoço");
    }

    @Test
    void agendamentoFeitoNaTelaPublicaApareceNoPainelAdminEPodeSerCancelado() {
        Servico servico = servicoService.criar("Manicure Gel", null, 60, new BigDecimal("90.00"), true);
        ProfissionalResponse ana = profissionalService.criar(
                new ProfissionalRequest("Ana Paula", "ana.integrado@studio.com", true, Set.of(servico.getId())));
        LocalDate amanha = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(1);
        profissionalService.adicionarHorario(
                ana.id(), new HorarioRequest(amanha.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(12, 0)));

        // Sessão anônima pública agenda pelo celular
        try (BrowserContext publicContext = criarContexto(390, 844)) {
            Page publicPage = criarPagina(publicContext);
            publicPage.navigate(url("/agendar"));
            publicPage.locator(".service-card[data-servico-id='" + servico.getId() + "']").click();
            publicPage.locator(".day-pill[data-dia='" + amanha + "']").click();
            publicPage.locator(".slot-tile").filter(new Locator.FilterOptions().setHasText("09:00")).click();
            publicPage.locator("#input-nome").fill("Fernanda Costa");
            publicPage.locator("#input-whatsapp").fill("11977776666");
            publicPage.locator("#btn-confirmar").click();
            assertThat(publicPage.locator("#confirmacao-widget")).isVisible();
        }

        // Sessão administrativa entra com Google mock, filtra e cancela o agendamento
        autenticarViaTelaLogin(page, "admin@ex.com", "Admin Studio");
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Agendamentos")).click();
        page.waitForURL("**/admin/agendamentos");

        page.locator("#fStatus").selectOption("AGENDADO");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Aplicar filtros")).click();

        Locator linhaFernanda = page.locator("table.ds-tabela tbody tr")
                .filter(new Locator.FilterOptions().setHasText("Fernanda Costa"));
        assertThat(linhaFernanda).isVisible();
        assertThat(linhaFernanda).containsText("Manicure Gel");

        // Ação destrutiva pede confirmação: recusar mantém o agendamento ativo
        List<String> dialogos = new ArrayList<>();
        page.onceDialog(dialog -> {
            dialogos.add(dialog.message());
            dialog.dismiss();
        });
        linhaFernanda.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Cancelar")).click();
        Assertions.assertThat(dialogos).hasSize(1);
        Assertions.assertThat(dialogos.get(0)).contains("Cancelar este agendamento");
        Assertions.assertThat(agendamentoRepository.findAll().get(0).getStatus())
                .isEqualTo(StatusAgendamento.AGENDADO);

        page.onceDialog(dialog -> dialog.accept());
        linhaFernanda.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Cancelar")).click();
        assertThat(page.locator(".ds-alerta-sucesso")).containsText("Agendamento cancelado");

        List<Agendamento> agendamentos = agendamentoRepository.findAll();
        Assertions.assertThat(agendamentos).hasSize(1);
        Assertions.assertThat(agendamentos.get(0).getStatus()).isEqualTo(StatusAgendamento.CANCELADO);
    }

    @Test
    void celularMostraTabelaComoCartoesComAcoesVisiveisENavegacaoInferior() {
        servicoService.criar("Manicure Gel", null, 60, new BigDecimal("90.00"), true);

        try (BrowserContext mobile = criarContexto(390, 844)) {
            Page mobilePage = criarPagina(mobile);
            autenticarViaTelaLogin(mobilePage, "admin@ex.com", "Admin Studio");
            mobilePage.navigate(url("/admin/servicos"));

            Locator abaAtiva = mobilePage.locator(".admin-nav-link[aria-current='page']");
            assertThat(abaAtiva).hasText("Serviços");
            // Navegação fixa na parte inferior da tela no mobile
            Assertions.assertThat(mobilePage.locator("nav.admin-nav").boundingBox().y).isGreaterThan(700);

            Locator linha = mobilePage.locator("table.ds-tabela tbody tr").first();
            assertThat(linha.locator("td[data-label='Ações']")).isVisible();
            Locator remover = linha.getByRole(AriaRole.BUTTON, new Locator.GetByRoleOptions().setName("Remover"));
            assertThat(remover).isVisible();
            Assertions.assertThat(remover.boundingBox().x + remover.boundingBox().width).isLessThanOrEqualTo(390);
            Assertions.assertThat(remover.boundingBox().height).isGreaterThanOrEqualTo(36);
        }
    }

    @Test
    void agendamentosSemCadastrosMostraOrientacaoDePrimeirosPassos() {
        autenticarViaTelaLogin(page, "admin@ex.com", "Admin Studio");
        page.navigate(url("/admin/agendamentos"));

        assertThat(page.locator(".admin-alerta-info")).containsText("é preciso ter ao menos um");
        assertThat(page.locator(".skip-link")).hasAttribute("href", "#conteudo");
    }

    @Test
    void erroDeValidacaoFocaPrimeiroCampoInvalido() {
        autenticarViaTelaLogin(page, "admin@ex.com", "Admin Studio");
        page.navigate(url("/admin/servicos"));

        // Desabilita validação nativa do navegador para exercitar o retorno de validação do servidor
        page.locator("form.admin-form-grid").evaluate("form => { form.noValidate = true; }");
        page.locator("#nome").fill("Manicure");
        page.locator("#duracaoMinutos").fill("0");
        page.locator("#preco").fill("50.00");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Cadastrar serviço")).click();

        assertThat(page.locator(".ds-alerta-erro")).containsText("Corrija os campos destacados");
        assertThat(page.locator("#duracaoMinutos")).hasAttribute("aria-invalid", "true");
        assertThat(page.locator("#duracaoMinutos")).isFocused();
    }

    @Test
    void novosAgendamentosNoPainelERelatoriosComFiltroECsv() {
        Servico servico = servicoService.criar("Esmaltação em Gel", null, 45, new BigDecimal("75.00"), true);
        ProfissionalResponse prof = profissionalService.criar(
                new ProfissionalRequest("Ana Paula", "ana.rel.e2e@studio.com", true, Set.of(servico.getId())));
        LocalDate amanha = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(1);
        profissionalService.adicionarHorario(
                prof.id(), new HorarioRequest(amanha.getDayOfWeek(), LocalTime.of(8, 0), LocalTime.of(18, 0)));

        // Admin visita o dashboard (marca última visita com 0 agendamentos)
        autenticarViaTelaLogin(page, "admin@ex.com", "Clara Admin");
        assertThat(page.locator("#novos-agendamentos")).isHidden();

        // Chegam 2 novos agendamentos da mesma cliente (recorrente)
        Agendamento ag1 = agendamentoService.criarPublico("Marina Recorrente", "+5511998887766",
                prof.id(), servico.getId(), amanha.atTime(9, 0));
        agendamentoService.concluir(ag1.getId());
        agendamentoService.criarPublico("Marina Recorrente", "+5511998887766",
                prof.id(), servico.getId(), amanha.atTime(11, 0));

        // Em outra tela do painel, o badge de novos agendamentos aparece com "2"
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Serviços")).click();
        page.waitForURL("**/admin/servicos");
        assertThat(page.locator(".admin-nav-badge")).hasText("2");

        // Ao voltar para a Visão Geral, exibe o card "Novos desde a última visita"
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Visão Geral")).click();
        page.waitForURL("**/admin");
        assertThat(page.locator("#novos-agendamentos")).isVisible();
        assertThat(page.locator("#novos-agendamentos")).containsText("Marina Recorrente");

        // Ao marcar como vistos, o card desaparece
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Marcar como vistos")).click();
        page.waitForURL("**/admin");
        assertThat(page.locator("#novos-agendamentos")).isHidden();

        // Relatórios: navega, aplica período, confere métricas e exportação CSV
        page.locator(".admin-nav-link", new Page.LocatorOptions().setHasText("Relatórios")).click();
        page.waitForURL("**/admin/relatorios");
        page.locator("#rDataInicio").fill(amanha.toString());
        page.locator("#rDataFim").fill(amanha.toString());
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("Aplicar período")).click();

        assertThat(page.locator("main.admin-main")).containsText("Esmaltação em Gel");
        assertThat(page.locator("main.admin-main")).containsText("Marina Recorrente");
        assertThat(page.locator("main.admin-main")).containsText("75,00");
        assertThat(page.locator("main.admin-main")).containsText("150,00");

        String csvHref = page.locator("#btn-exportar-csv").getAttribute("href");
        var respostaCsv = page.request().get(url(csvHref));
        Assertions.assertThat(respostaCsv.status()).isEqualTo(200);
        Assertions.assertThat(respostaCsv.headers().get("content-type")).contains("text/csv");
        Assertions.assertThat(respostaCsv.text()).contains("Marina Recorrente", "Esmaltação em Gel");
    }
}

package com.plataforma.agendamento.e2e;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.PlaywrightException;
import com.microsoft.playwright.Route;
import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.application.agendamento.AgendamentoService;
import com.plataforma.agendamento.application.bloqueio.BloqueioAgendaService;
import com.plataforma.agendamento.application.cliente.ClienteService;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.infrastructure.HorarioAtendimentoRepository;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.bloqueio.BloqueioAgendaRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import com.plataforma.agendamento.web.publico.RateLimitAutoatendimentoInterceptor;
import com.plataforma.agendamento.web.publico.RateLimiterPorIp;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Classe base para testes ponta a ponta (E2E) com Playwright for Java em Chromium headless.
 *
 * <p>Sobe a aplicação real em porta aleatória com banco H2 (perfil {@code test}), reutiliza uma
 * instância de navegador por classe de teste e isola contexto/cookies, banco de dados e rate limit
 * a cada método de teste.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(MockGoogleSsoTestConfig.class)
abstract class BaseE2ETest {

    private static final double TIMEOUT_PADRAO_MS = 10_000;

    private static Playwright playwright;
    private static Browser browser;

    @LocalServerPort
    protected int port;

    @Autowired
    protected AgendamentoRepository agendamentoRepository;

    @Autowired
    protected BloqueioAgendaRepository bloqueioRepository;

    @Autowired
    protected HorarioAtendimentoRepository horarioRepository;

    @Autowired
    protected ProfissionalRepository profissionalRepository;

    @Autowired
    protected ServicoRepository servicoRepository;

    @Autowired
    protected ClienteRepository clienteRepository;

    @Autowired
    protected UsuarioRepository usuarioRepository;

    @Autowired
    protected ServicoService servicoService;

    @Autowired
    protected ProfissionalService profissionalService;

    @Autowired
    protected ClienteService clienteService;

    @Autowired
    protected BloqueioAgendaService bloqueioService;

    @Autowired
    protected AgendamentoService agendamentoService;

    @Autowired
    protected EstabelecimentoService estabelecimentoService;

    @Autowired
    protected RateLimiterPorIp rateLimiterPorIp;

    @Autowired
    protected RateLimitAutoatendimentoInterceptor rateLimitAutoatendimentoInterceptor;

    protected BrowserContext context;
    protected Page page;

    @BeforeAll
    static void iniciarNavegador() {
        playwright = Playwright.create(new Playwright.CreateOptions()
                .setEnv(Map.of("PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD", "1")));
        BrowserType.LaunchOptions opcoes = new BrowserType.LaunchOptions().setHeadless(true);
        try {
            browser = playwright.chromium().launch(opcoes);
        } catch (PlaywrightException ex) {
            if (ex.getMessage() == null || !ex.getMessage().contains("Executable doesn't exist")) {
                throw ex;
            }
            instalarChromiumSobDemanda();
            browser = playwright.chromium().launch(opcoes);
        }
    }

    private static void instalarChromiumSobDemanda() {
        String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classpath = System.getProperty("java.class.path");
        ProcessBuilder pb = new ProcessBuilder(
                javaBin, "-cp", classpath, "com.microsoft.playwright.CLI", "install", "chromium");
        pb.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        pb.redirectError(ProcessBuilder.Redirect.DISCARD);
        try {
            int codigo = pb.start().waitFor();
            if (codigo != 0) {
                throw new IllegalStateException(
                        "Falha ao instalar Chromium do Playwright (exit=" + codigo + ")");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Instalação do Chromium interrompida", ex);
        } catch (IOException ex) {
            throw new IllegalStateException("Erro ao iniciar instalação do Chromium do Playwright", ex);
        }
    }

    @AfterAll
    static void encerrarNavegador() {
        if (browser != null) {
            browser.close();
            browser = null;
        }
        if (playwright != null) {
            playwright.close();
            playwright = null;
        }
    }

    @BeforeEach
    void prepararAmbiente() {
        limparEstado();
        context = criarContexto(1280, 900);
        page = criarPagina(context);
    }

    @AfterEach
    void encerrarAmbiente() {
        if (context != null) {
            context.close();
            context = null;
            page = null;
        }
        limparEstado();
    }

    /**
     * Limpa repositórios na ordem segura de chaves estrangeiras e reinicia o rate limiter.
     */
    protected void limparEstado() {
        agendamentoRepository.deleteAll();
        bloqueioRepository.deleteAll();
        horarioRepository.deleteAll();
        profissionalRepository.deleteAll();
        servicoRepository.deleteAll();
        clienteRepository.deleteAll();
        usuarioRepository.deleteAll();
        estabelecimentoService.atualizar("Agenda", null, null, null, null, "America/Sao_Paulo", null);
        estabelecimentoService.atualizarAntecedenciaMinima(Estabelecimento.PADRAO_ANTECEDENCIA_MINIMA_HORAS);
        rateLimiterPorIp.limpar();
        rateLimitAutoatendimentoInterceptor.limpar();
    }

    /**
     * Cria um novo contexto isolado de navegador (cookies e sessão próprios) com o viewport pedido.
     *
     * @param largura largura do viewport em pixels
     * @param altura altura do viewport em pixels
     * @return contexto criado
     */
    protected BrowserContext criarContexto(int largura, int altura) {
        return browser.newContext(new Browser.NewContextOptions()
                .setViewportSize(largura, altura)
                .setLocale("pt-BR")
                .setTimezoneId(ZoneId.systemDefault().getId()));
    }

    /**
     * Cria uma página no contexto informado com timeout padrão configurado.
     *
     * @param browserContext contexto de navegador
     * @return página pronta para uso
     */
    protected Page criarPagina(BrowserContext browserContext) {
        Page novaPagina = browserContext.newPage();
        novaPagina.setDefaultTimeout(TIMEOUT_PADRAO_MS);
        return novaPagina;
    }

    /**
     * Monta a URL absoluta da aplicação em execução para o caminho informado.
     *
     * @param caminho caminho relativo iniciado por {@code /}
     * @return URL completa apontando para {@code localhost} na porta do teste
     */
    protected String url(String caminho) {
        return "http://localhost:" + port + caminho;
    }

    /**
     * Intercepta o redirecionamento do botão "Entrar com Google" ({@code /oauth2/authorization/google})
     * para concluir o login OIDC contra o endpoint mock local de testes.
     *
     * @param pagina página do Playwright onde o clique será feito
     * @param email e-mail retornado pelo provedor mock
     * @param nome nome completo retornado pelo provedor mock
     * @param verificado indica se o e-mail está verificado no Google
     */
    protected void interceptarLoginGoogle(Page pagina, String email, String nome, boolean verificado) {
        String destino = url(MockGoogleSsoTestConfig.ROTA_MOCK_LOGIN
                + "?email=" + codificar(email)
                + "&nome=" + codificar(nome)
                + "&verificado=" + verificado);
        pagina.route("**/oauth2/authorization/google", route -> route.fulfill(new Route.FulfillOptions()
                .setStatus(302)
                .setHeaders(Map.of("Location", destino))));
    }

    /**
     * Executa o fluxo completo de login mock clicando no botão real "Entrar com Google" em {@code /login}.
     *
     * @param pagina página do Playwright
     * @param email e-mail do usuário mock
     * @param nome nome de exibição do usuário mock
     */
    protected void autenticarViaTelaLogin(Page pagina, String email, String nome) {
        interceptarLoginGoogle(pagina, email, nome, true);
        pagina.navigate(url("/login"));
        pagina.locator("a.btn-google").click();
        pagina.waitForURL("**/admin");
    }

    private static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }
}

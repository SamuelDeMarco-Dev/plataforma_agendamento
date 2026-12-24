package com.plataforma.agendamento.web.publico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.application.cliente.ClienteContaService;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import com.plataforma.agendamento.infrastructure.security.SecurityConfig;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Login do cliente com Google em /agendar: papel CLIENTE separado de ADMIN, bootstrap do dono
 * isolado no login do painel, "Meus agendamentos" e vínculo do WhatsApp no primeiro agendamento.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClienteLoginTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private ClienteContaService contaService;

    @Autowired
    private UsuarioRepository usuarios;

    @Autowired
    private ClienteRepository clientes;

    @BeforeEach
    @AfterEach
    void limpar() {
        RequestContextHolder.resetRequestAttributes();
        usuarios.deleteAll();
        clientes.deleteAll();
    }

    private static OidcUser google(String sub, String email) {
        Instant agora = Instant.now();
        Map<String, Object> claims = Map.of("sub", sub, "email", email, "email_verified", true, "name", "Maria G");
        OidcIdToken token = new OidcIdToken("t", agora, agora.plusSeconds(60), claims);
        return new DefaultOidcUser(List.of(), token);
    }

    private static RequestPostProcessor clienteLogado(String sub, String email) {
        return oidcLogin().idToken(t -> t.subject(sub).claim("email", email).claim("name", "Maria G"))
                .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"));
    }

    private static void sessaoDeCliente() {
        MockHttpServletRequest req = new MockHttpServletRequest();
        MockHttpSession sessao = new MockHttpSession();
        sessao.setAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE, "/agendar");
        req.setSession(sessao);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    @Test
    void loginDeClienteSoConcedeRoleClienteENuncaCriaUsuarioNemDono() {
        sessaoDeCliente();

        OidcUser mapeado = SecurityConfig.mapearPorOrigem(google("s1", "primeiro@ex.com"), authService, contaService);

        assertThat(mapeado.getAuthorities()).extracting(Object::toString)
                .contains("ROLE_CLIENTE").doesNotContain("ROLE_ADMIN");
        assertThat(usuarios.count()).isZero();
        assertThat(authService.listarAdmins()).isEmpty();
    }

    @Test
    void bootstrapDoDonoAcontecePeloLoginDoPainelMesmoDepoisDeUmLoginDeCliente() {
        sessaoDeCliente();
        SecurityConfig.mapearPorOrigem(google("s1", "cliente@ex.com"), authService, contaService);
        RequestContextHolder.resetRequestAttributes();

        OidcUser painel = SecurityConfig.mapearPorOrigem(google("s2", "dono@ex.com"), authService, contaService);

        assertThat(painel.getAuthorities()).extracting(Object::toString).contains("ROLE_ADMIN");
        assertThat(usuarios.findByEmail("dono@ex.com").orElseThrow().isDono()).isTrue();
        assertThat(usuarios.findByEmail("cliente@ex.com")).isEmpty();
    }

    @Test
    void loginDoPainelSemMarcaDeClienteSegueRegrasAtuais() {
        OidcUser painel = SecurityConfig.mapearPorOrigem(google("s2", "dono@ex.com"), authService, contaService);

        assertThat(painel.getAuthorities()).extracting(Object::toString).contains("ROLE_ADMIN");
        assertThat(authService.sincronizar("dono@ex.com", "Dono").getPapel()).isEqualTo(Papel.ADMIN);
    }

    @Test
    void clienteLogadoNaoAcessaPainelNemApiAdmin() throws Exception {
        mvc.perform(get("/admin").with(clienteLogado("s1", "c@ex.com"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/servicos").with(clienteLogado("s1", "c@ex.com"))).andExpect(status().isForbidden());
    }

    @Test
    void meusAgendamentosExigeLoginDeClienteERedirecionaParaEntrar() throws Exception {
        mvc.perform(get("/meus-agendamentos"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/cliente/entrar?retorno=/meus-agendamentos"));
    }

    @Test
    void adminSemPapelClienteNaoVeMeusAgendamentos() throws Exception {
        mvc.perform(get("/meus-agendamentos").with(oidcLogin()
                        .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void entrarMarcaASessaoComoClienteEIniciaOAuthComRetornoSeguro() throws Exception {
        MockHttpSession sessao = new MockHttpSession();
        mvc.perform(get("/cliente/entrar").param("retorno", "https://mal.example/").session(sessao))
                .andExpect(redirectedUrl("/oauth2/authorization/google"));
        assertThat(sessao.getAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE)).isEqualTo("/agendar");

        mvc.perform(get("/cliente/entrar").param("retorno", "/meus-agendamentos").session(sessao))
                .andExpect(redirectedUrl("/oauth2/authorization/google"));
        assertThat(sessao.getAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE)).isEqualTo("/meus-agendamentos");
    }

    @Test
    void telaDeLoginDoPainelDescartaMarcaDeClienteDeTentativaAnterior() throws Exception {
        MockHttpSession sessao = new MockHttpSession();
        sessao.setAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE, "/agendar");
        mvc.perform(get("/login").session(sessao)).andExpect(status().isOk());
        assertThat(sessao.getAttribute(SecurityConfig.ATRIBUTO_RETORNO_CLIENTE)).isNull();
    }

    @Test
    void agendarMostraPerfilPreenchidoParaClienteVinculado() throws Exception {
        contaService.garantirConta("s1", "c@ex.com", "Maria G", "+5511999990000");

        mvc.perform(get("/agendar").with(clienteLogado("s1", "c@ex.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-cliente-nome=\"Maria G\"")))
                .andExpect(content().string(containsString("data-cliente-whatsapp=\"+5511999990000\"")))
                .andExpect(content().string(containsString("link-meus-agendamentos")));
    }

    @Test
    void meusAgendamentosListaPerfilESalvaAlteracoes() throws Exception {
        contaService.garantirConta("s1", "c@ex.com", "Maria G", "+5511999990000");

        mvc.perform(get("/meus-agendamentos").with(clienteLogado("s1", "c@ex.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nenhum agendamento futuro.")))
                .andExpect(content().string(containsString("+5511999990000")));

        mvc.perform(post("/meus-agendamentos/perfil").with(clienteLogado("s1", "c@ex.com")).with(csrf())
                        .param("nome", "Maria Nova").param("whatsapp", "(21) 97777-6666"))
                .andExpect(redirectedUrl("/meus-agendamentos"));

        Cliente salvo = clientes.findByGoogleSubject("s1").orElseThrow();
        assertThat(salvo.getNome()).isEqualTo("Maria Nova");
        assertThat(salvo.getTelefone()).isEqualTo("+5521977776666");
    }
}

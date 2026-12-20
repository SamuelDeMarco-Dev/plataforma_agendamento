package com.plataforma.agendamento.web.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.infrastructure.security.SecurityConfig;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Testes do login com Google SSO: proteção de rotas por papel, rotas públicas e atribuição de papel.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GoogleSsoTest {

    private static final String SERVICO = "{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":20}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository repository;

    @Autowired
    private AuthService authService;

    @BeforeEach
    void limpar() {
        repository.deleteAll();
    }

    @Test
    void semLoginApiRetorna401Padronizado() throws Exception {
        mvc.perform(get("/api/servicos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensagem").exists());
    }

    @Test
    void semLoginPaginaProtegidaNaoExisteMasRotasPublicasAbrem() throws Exception {
        mvc.perform(get("/agendar/qualquer")).andExpect(status().isNotFound());
        mvc.perform(get("/api/publico/qualquer")).andExpect(status().isNotFound());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    @Test
    void inicioDoLoginRedirecionaParaOGoogle() throws Exception {
        mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("accounts.google.com")));
    }

    @Test
    void respostasIncluemCabecalhosDeSeguranca() throws Exception {
        mvc.perform(get("/actuator/health").secure(true))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.containsString("default-src 'self'")))
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Strict-Transport-Security",
                        org.hamcrest.Matchers.containsString("max-age=31536000")));
    }

    @Test
    void adminLogadoAcessaRotasAdministrativas() throws Exception {
        mvc.perform(post("/api/servicos").with(oauth2Login()
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(SERVICO))
                .andExpect(status().isCreated());
    }

    @Test
    void usuarioSemPapelAdminRecebe403() throws Exception {
        mvc.perform(get("/api/servicos").with(oauth2Login()
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void rotasDeLoginPorSenhaForamRemovidas() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/registro").with(oauth2Login()
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void sincronizarAtribuiAdminSoParaEmailsDaLista() {
        assertThat(authService.sincronizar(" Admin@Ex.com ", "Ana").getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(authService.sincronizar("outro@ex.com", "Outro").getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(authService.sincronizar("bia@ex.com", "Bia").getPapel()).isEqualTo(Papel.CLIENTE);
        assertThat(authService.sincronizar(null, null).getPapel()).isEqualTo(Papel.CLIENTE);
    }

    @Test
    void sincronizarAtualizaUsuarioExistenteSemDuplicar() {
        authService.sincronizar("bia@ex.com", "Bia");
        authService.sincronizar("BIA@ex.com", "Bia Silva");
        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.findByEmail("bia@ex.com")).get().extracting(u -> u.getNome()).isEqualTo("Bia Silva");
    }

    @Test
    void mapearAdicionaPapelEExigeEmailVerificado() {
        OidcUser ok = oidc("admin@ex.com", true);
        OidcUser mapeado = SecurityConfig.mapear(ok, authService);
        assertThat(mapeado.getAuthorities()).extracting(Object::toString).contains("ROLE_ADMIN");
        assertThat(repository.findByEmail("admin@ex.com")).isPresent();

        OidcUser naoVerificado = oidc("x@ex.com", false);
        assertThatThrownBy(() -> SecurityConfig
                .mapear(naoVerificado, authService)).isInstanceOf(OAuth2AuthenticationException.class);
    }

    private static OidcUser oidc(String email, boolean verificado) {
        OidcUser user = mock(OidcUser.class);
        when(user.getEmail()).thenReturn(email);
        when(user.getEmailVerified()).thenReturn(verificado);
        when(user.getFullName()).thenReturn("Nome");
        when(user.getAuthorities()).thenReturn(List.of());
        OidcIdToken token = new OidcIdToken("t", null, null, Map.of("sub", "1"));
        when(user.getIdToken()).thenReturn(token);
        return user;
    }
}

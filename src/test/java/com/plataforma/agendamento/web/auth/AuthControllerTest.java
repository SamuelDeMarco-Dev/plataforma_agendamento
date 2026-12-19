package com.plataforma.agendamento.web.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.plataforma.agendamento.application.auth.AdminInicial;
import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Testes de integração da autenticação JWT ({@code /api/auth}) e da proteção de {@code /api/**}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerTest {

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

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String credenciais(String email, String senha) {
        return "{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}";
    }

    private static String bearer(ResultActions r) throws Exception {
        String body = r.andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    @Test
    void semTokenRetorna401Padronizado() throws Exception {
        mvc.perform(get("/api/servicos"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.mensagem").exists());
    }

    @Test
    void tokenInvalidoRetorna401() throws Exception {
        mvc.perform(get("/api/servicos").header(HttpHeaders.AUTHORIZATION, "Bearer invalido"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void registroRetornaTokenDeClienteComAcessoRestrito() throws Exception {
        ResultActions registro = postJson("/api/auth/registro", credenciais("Bia@Ex.com", "segredo123"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.papel").value("CLIENTE"))
                .andExpect(jsonPath("$.expiraEmSegundos").value(3600));
        String token = bearer(registro);
        assertThat(repository.findByEmail("bia@ex.com")).isPresent();

        mvc.perform(get("/api/servicos").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isOk());
        mvc.perform(post("/api/servicos").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content(SERVICO))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mvc.perform(delete("/api/clientes/1").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
    }

    @Test
    void registroDuplicadoEInvalido() throws Exception {
        postJson("/api/auth/registro", credenciais("bia@ex.com", "segredo123")).andExpect(status().isCreated());
        postJson("/api/auth/registro", credenciais("BIA@ex.com", "outra-senha"))
                .andExpect(status().isConflict());
        postJson("/api/auth/registro", credenciais("nao-e-email", "curta"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.email").exists())
                .andExpect(jsonPath("$.campos.senha").exists());
    }

    @Test
    void loginDeAdminPermiteCadastro() throws Exception {
        authService.registrar("admin@ex.com", "admin-senha", Papel.ADMIN);
        String token = bearer(postJson("/api/auth/login", credenciais("ADMIN@ex.com", "admin-senha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.papel").value("ADMIN")));

        mvc.perform(post("/api/servicos").header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON).content(SERVICO))
                .andExpect(status().isCreated());
    }

    @Test
    void loginComCredenciaisInvalidasRetorna401() throws Exception {
        authService.registrar("bia@ex.com", "segredo123", Papel.CLIENTE);
        postJson("/api/auth/login", credenciais("bia@ex.com", "errada"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        postJson("/api/auth/login", credenciais("ninguem@ex.com", "segredo123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminInicialCriadoUmaVez() throws Exception {
        new AdminInicial(authService, repository, "", "x").run(null);
        assertThat(repository.count()).isZero();
        AdminInicial inicial = new AdminInicial(authService, repository, "Root@Ex.com", "root-senha");
        inicial.run(null);
        inicial.run(null);
        assertThat(repository.findByEmail("root@ex.com")).get()
                .extracting(u -> u.getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(repository.count()).isEqualTo(1);
    }
}

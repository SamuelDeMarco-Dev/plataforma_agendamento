package com.plataforma.agendamento.infrastructure.security;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Garante o comportamento do login local de admin conforme o perfil ativo. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SemLoginAdminTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void loginLocalNaoExisteForaDoPerfilDev() throws Exception {
        mvc.perform(post("/login").param("username", "admin").param("password", "admin").with(csrf()))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void telaNaoMostraFormularioLocal() throws Exception {
        mvc.perform(get("/login")).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"password\""))))
                .andExpect(content().string(containsString("Entrar com Google")));
    }
}

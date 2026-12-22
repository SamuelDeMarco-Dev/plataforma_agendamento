package com.plataforma.agendamento.web.admin;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Testes da página de referência do design system.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminEstiloControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void adminVeComponentes() throws Exception {
        mvc.perform(get("/admin/estilo")
                        .with(oauth2Login().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/estilo"))
                .andExpect(content().string(containsString("ds-btn-primario")));
    }

    @Test
    void anonimoNaoVe() throws Exception {
        mvc.perform(get("/admin/estilo")).andExpect(status().is3xxRedirection());
    }

    @Test
    void cssEstatico() throws Exception {
        mvc.perform(get("/css/tokens.css")).andExpect(status().isOk());
    }
}

package com.plataforma.agendamento.web;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Testes de integração da API {@code /api/servicos} (H2 + Flyway).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
class ServicoControllerTest {

    private static final String VALIDO =
            "{\"nome\":\"Manicure\",\"descricao\":\"Mãos\",\"duracaoMinutos\":45,\"preco\":40.00}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ServicoRepository repository;

    @BeforeEach
    void limpar() {
        repository.deleteAll();
    }

    @Test
    void cicloCompletoCrud() throws Exception {
        String body = mvc.perform(post("/api/servicos").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.nome").value("Manicure"))
                .andExpect(jsonPath("$.ativo").value(true))
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.id");

        mvc.perform(get("/api/servicos")).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/servicos/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.duracaoMinutos").value(45));

        mvc.perform(put("/api/servicos/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"Pedicure\",\"duracaoMinutos\":60,\"preco\":50,\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Pedicure"))
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(delete("/api/servicos/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/servicos/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void validacaoRetorna400ComCampos() throws Exception {
        mvc.perform(post("/api/servicos").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"\",\"duracaoMinutos\":0,\"preco\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").exists())
                .andExpect(jsonPath("$.campos.duracaoMinutos").exists())
                .andExpect(jsonPath("$.campos.preco").exists());
    }

    @Test
    void corpoInvalidoRetorna400() throws Exception {
        mvc.perform(post("/api/servicos").contentType(MediaType.APPLICATION_JSON).content("{x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Corpo da requisição inválido"));
    }

    @Test
    void atualizarOuRemoverInexistenteRetorna404() throws Exception {
        mvc.perform(put("/api/servicos/999").contentType(MediaType.APPLICATION_JSON).content(VALIDO))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/servicos/999")).andExpect(status().isNotFound());
    }
}

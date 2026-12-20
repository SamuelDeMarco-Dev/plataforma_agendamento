package com.plataforma.agendamento.web.cliente;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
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
 * Testes de integração da API {@code /api/clientes}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
class ClienteControllerTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ClienteRepository repository;

    @BeforeEach
    void limpar() {
        repository.deleteAll();
    }

    private static String json(String nome, String email, String telefone) {
        return "{\"nome\":\"" + nome + "\",\"email\":\"" + email + "\",\"telefone\":\"" + telefone + "\"}";
    }

    private long criar(String nome, String email) throws Exception {
        String body = mvc.perform(post("/api/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content(json(nome, email, "(49) 99999-0000")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void criaClienteNormalizandoEmail() throws Exception {
        mvc.perform(post("/api/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content(json(" Ana ", "ANA@Mail.com", "49999990000")))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.nome").value("Ana"))
                .andExpect(jsonPath("$.email").value("ana@mail.com"));
    }

    @Test
    void listaBuscaAtualizaERemove() throws Exception {
        long id = criar("Bruno", "bruno@mail.com");
        criar("Ana", "ana@mail.com");

        mvc.perform(get("/api/clientes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nome").value("Ana"));

        mvc.perform(get("/api/clientes/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("bruno@mail.com"));

        mvc.perform(put("/api/clientes/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(json("Bruno S", "bruno@mail.com", "+55 49 3333-0000")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Bruno S"))
                .andExpect(jsonPath("$.telefone").value("+55 49 3333-0000"));

        mvc.perform(delete("/api/clientes/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/clientes/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void rejeitaEmailDuplicado() throws Exception {
        long id = criar("Ana", "ana@mail.com");
        criar("Bia", "bia@mail.com");

        mvc.perform(post("/api/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content(json("Outra", "ANA@mail.com", "49999990000")))
                .andExpect(status().isConflict());

        mvc.perform(put("/api/clientes/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content(json("Ana", "bia@mail.com", "49999990000")))
                .andExpect(status().isConflict());
    }

    @Test
    void criaEAtualizaClientesComEmailOpcional() throws Exception {
        String body = mvc.perform(post("/api/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Julia\",\"telefone\":\"+5511999991111\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nome").value("Julia"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        mvc.perform(post("/api/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Paula\",\"email\":\"\",\"telefone\":\"+5511999992222\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").doesNotExist());

        mvc.perform(put("/api/clientes/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Julia Silva\",\"email\":null,\"telefone\":\"+5511999991111\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Julia Silva"))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void rejeitaDadosInvalidos() throws Exception {
        mvc.perform(post("/api/clientes").contentType(MediaType.APPLICATION_JSON)
                        .content(json("", "nao-e-email", "abc")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").exists())
                .andExpect(jsonPath("$.campos.email").exists())
                .andExpect(jsonPath("$.campos.telefone").exists());
    }

    @Test
    void retorna404ParaInexistente() throws Exception {
        mvc.perform(put("/api/clientes/999").contentType(MediaType.APPLICATION_JSON)
                        .content(json("X", "x@mail.com", "49999990000")))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/clientes/999")).andExpect(status().isNotFound());
    }
}

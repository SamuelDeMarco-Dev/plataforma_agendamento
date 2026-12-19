package com.plataforma.agendamento.web;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes de integração da API de profissionais e horários (H2 + Flyway).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
@Transactional
class ProfissionalControllerTest {

    private static final String BASE = "/api/profissionais";

    @Autowired
    private MockMvc mvc;

    private long servico() throws Exception {
        String body = mvc.perform(post("/api/servicos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Corte\",\"duracaoMinutos\":30,\"preco\":50.00}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long criar(String email) throws Exception {
        String ids = servico() + "," + servico();
        String body = mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ana\",\"email\":\"" + email + "\",\"servicoIds\":[" + ids + "]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ativo").value(true))
                .andExpect(jsonPath("$.servicoIds", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String horario(String dia, String inicio, String fim) {
        return "{\"diaSemana\":\"" + dia + "\",\"inicio\":\"" + inicio + "\",\"fim\":\"" + fim + "\"}";
    }

    @Test
    void crudDeProfissional() throws Exception {
        long id = criar("ana@ex.com");
        mvc.perform(get(BASE)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get(BASE + "/" + id)).andExpect(jsonPath("$.email").value("ana@ex.com"));
        mvc.perform(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Ana B\",\"email\":\"ana@ex.com\",\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Ana B"))
                .andExpect(jsonPath("$.ativo").value(false))
                .andExpect(jsonPath("$.servicoIds", hasSize(0)));
        mvc.perform(delete(BASE + "/" + id)).andExpect(status().isNoContent());
        mvc.perform(get(BASE + "/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void validaEmailEDuplicidade() throws Exception {
        long id = criar("a@ex.com");
        criar("b@ex.com");
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"\",\"email\":\"invalido\"}")).andExpect(status().isBadRequest());
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"X\",\"email\":\"A@ex.com\"}")).andExpect(status().isConflict());
        mvc.perform(put(BASE + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"X\",\"email\":\"b@ex.com\"}")).andExpect(status().isConflict());
        mvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"X\",\"email\":\"d@ex.com\",\"servicoIds\":[99999]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(BASE + "/999").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"X\",\"email\":\"c@ex.com\"}")).andExpect(status().isNotFound());
    }

    @Test
    void gerenciaHorarios() throws Exception {
        long id = criar("h@ex.com");
        String url = BASE + "/" + id + "/horarios";
        String body = mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                        .content(horario("MONDAY", "13:00", "18:00")))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long horarioId = ((Number) JsonPath.read(body, "$.id")).longValue();
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content(horario("MONDAY", "08:00", "12:00"))).andExpect(status().isCreated());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content(horario("TUESDAY", "08:00", "12:00"))).andExpect(status().isCreated());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content(horario("MONDAY", "11:00", "14:00"))).andExpect(status().isConflict());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content(horario("FRIDAY", "10:00", "09:00"))).andExpect(status().isBadRequest());
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content("{\"diaSemana\":\"FRIDAY\"}")).andExpect(status().isBadRequest());
        mvc.perform(get(url)).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].inicio").value("08:00:00"))
                .andExpect(jsonPath("$[2].diaSemana").value("TUESDAY"));
        mvc.perform(delete(url + "/" + horarioId)).andExpect(status().isNoContent());
        mvc.perform(delete(url + "/" + horarioId)).andExpect(status().isNotFound());
        mvc.perform(get(BASE + "/999/horarios")).andExpect(status().isNotFound());
        mvc.perform(delete(BASE + "/" + id)).andExpect(status().isNoContent());
    }
}

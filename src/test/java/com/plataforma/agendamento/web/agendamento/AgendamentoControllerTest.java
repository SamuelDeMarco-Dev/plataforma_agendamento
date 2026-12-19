package com.plataforma.agendamento.web.agendamento;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes de integração da API de agendamentos (H2 + Flyway). 2099-01-05 é uma segunda-feira.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
@Transactional
class AgendamentoControllerTest {

    private static final String BASE = "/api/agendamentos";
    private static final String SEGUNDA = "2099-01-05T";

    @Autowired
    private MockMvc mvc;

    private long cliente;
    private long servico;
    private long outroServico;
    private long profissional;

    private long id(ResultActions r) throws Exception {
        String body = r.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @BeforeEach
    void dados() throws Exception {
        cliente = id(postJson("/api/clientes",
                "{\"nome\":\"Bia\",\"email\":\"bia@ex.com\",\"telefone\":\"11999990000\"}"));
        servico = id(postJson("/api/servicos", "{\"nome\":\"Corte\",\"duracaoMinutos\":60,\"preco\":50.00}"));
        outroServico = id(postJson("/api/servicos", "{\"nome\":\"Barba\",\"duracaoMinutos\":30,\"preco\":30}"));
        profissional = id(postJson("/api/profissionais",
                "{\"nome\":\"Ana\",\"email\":\"ana@ex.com\",\"servicoIds\":[" + servico + "]}"));
        postJson("/api/profissionais/" + profissional + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"08:00\",\"fim\":\"12:00\"}")
                .andExpect(status().isCreated());
    }

    private String req(long servicoId, String inicio) {
        return "{\"clienteId\":" + cliente + ",\"profissionalId\":" + profissional + ",\"servicoId\":" + servicoId
                + ",\"inicio\":\"" + inicio + "\"}";
    }

    @Test
    void criaListaBuscaECancela() throws Exception {
        long id = id(postJson(BASE, req(servico, SEGUNDA + "09:00"))
                .andExpect(jsonPath("$.fim").value(SEGUNDA + "10:00:00"))
                .andExpect(jsonPath("$.status").value("AGENDADO")));
        mvc.perform(get(BASE)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get(BASE + "/" + id)).andExpect(jsonPath("$.clienteId").value(cliente));
        postJson(BASE, req(servico, SEGUNDA + "09:30")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        mvc.perform(patch(BASE + "/" + id + "/cancelar")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"));
        postJson(BASE, req(servico, SEGUNDA + "09:30")).andExpect(status().isCreated());
        postJson(BASE, req(servico, SEGUNDA + "10:30")).andExpect(status().isCreated());
    }

    @Test
    void rejeitaViolacoesDeRegra() throws Exception {
        postJson(BASE, req(servico, "2000-01-03T09:00")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").value("Não é possível agendar no passado"));
        postJson(BASE, req(servico, SEGUNDA + "11:30")).andExpect(status().isUnprocessableEntity());
        postJson(BASE, req(servico, SEGUNDA + "07:00")).andExpect(status().isUnprocessableEntity());
        postJson(BASE, req(servico, "2099-01-06T09:00")).andExpect(status().isUnprocessableEntity());
        postJson(BASE, req(servico, SEGUNDA + "23:30")).andExpect(status().isUnprocessableEntity());
        postJson(BASE, req(outroServico, SEGUNDA + "09:00")).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").value("Profissional não atende o serviço informado"));
        postJson(BASE, req(999, SEGUNDA + "09:00")).andExpect(status().isUnprocessableEntity());
        postJson(BASE, "{\"clienteId\":999,\"profissionalId\":" + profissional + ",\"servicoId\":" + servico
                + ",\"inicio\":\"" + SEGUNDA + "09:00\"}").andExpect(status().isUnprocessableEntity());
        postJson(BASE, "{\"clienteId\":" + cliente + ",\"profissionalId\":999,\"servicoId\":" + servico
                + ",\"inicio\":\"" + SEGUNDA + "09:00\"}").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void validacaoENaoEncontrado() throws Exception {
        postJson(BASE, "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.clienteId").exists())
                .andExpect(jsonPath("$.campos.inicio").exists());
        mvc.perform(get(BASE + "/999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Agendamento não encontrado: 999"));
        mvc.perform(patch(BASE + "/999/cancelar")).andExpect(status().isNotFound());
        mvc.perform(get("/api/profissionais/999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Profissional não encontrado"));
    }

    private ResultActions remarcar(long id, String inicio) throws Exception {
        return mvc.perform(patch(BASE + "/" + id + "/remarcar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"inicio\":\"" + inicio + "\"}"));
    }

    @Test
    void remarcaComRevalidacaoDeConflito() throws Exception {
        long a = id(postJson(BASE, req(servico, SEGUNDA + "09:00")));
        long b = id(postJson(BASE, req(servico, SEGUNDA + "10:00")));
        remarcar(a, SEGUNDA + "08:30").andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value(SEGUNDA + "08:30:00"))
                .andExpect(jsonPath("$.fim").value(SEGUNDA + "09:30:00"));
        remarcar(a, SEGUNDA + "09:00").andExpect(status().isOk());
        remarcar(b, SEGUNDA + "09:30").andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Horário conflita com outro agendamento do profissional"));
        remarcar(a, SEGUNDA + "11:30").andExpect(status().isUnprocessableEntity());
        remarcar(a, "2000-01-03T09:00").andExpect(status().isUnprocessableEntity());
        remarcar(a, SEGUNDA + "11:00").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AGENDADO"));
        remarcar(b, SEGUNDA + "09:00").andExpect(status().isOk());
    }

    @Test
    void transicoesDeStatusInvalidas() throws Exception {
        long id = id(postJson(BASE, req(servico, SEGUNDA + "09:00")));
        mvc.perform(patch(BASE + "/" + id + "/cancelar")).andExpect(status().isOk());
        mvc.perform(patch(BASE + "/" + id + "/cancelar")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Não é possível cancelar um agendamento com status CANCELADO"));
        remarcar(id, SEGUNDA + "10:00").andExpect(status().isConflict());
        remarcar(999, SEGUNDA + "10:00").andExpect(status().isNotFound());
        mvc.perform(patch(BASE + "/" + id + "/remarcar").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.inicio").exists());
    }
}

package com.plataforma.agendamento.web.publico;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes de integração de {@code GET /api/publico/horarios}. 2099-01-05 é uma segunda-feira.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HorariosPublicosControllerTest {

    private static final String URL = "/api/publico/horarios";
    private static final String DIA = "2099-01-05";

    @Autowired
    private MockMvc mvc;

    private long servico;
    private long ana;
    private long carla;
    private long cliente;

    private ResultActions admin(String url, String json) throws Exception {
        return mvc.perform(post(url).with(user("adm").roles("ADMIN")).with(
                org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long id(ResultActions r) throws Exception {
        String body = r.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @BeforeEach
    void dados() throws Exception {
        cliente = id(admin("/api/clientes",
                "{\"nome\":\"Bia\",\"email\":\"bia.hor@ex.com\",\"telefone\":\"11999990000\"}"));
        servico = id(admin("/api/servicos", "{\"nome\":\"Corte\",\"duracaoMinutos\":60,\"preco\":45.00}"));
        ana = id(admin("/api/profissionais",
                "{\"nome\":\"Ana\",\"email\":\"ana.hor@ex.com\",\"servicoIds\":[" + servico + "]}"));
        carla = id(admin("/api/profissionais",
                "{\"nome\":\"Carla\",\"email\":\"carla.hor@ex.com\",\"servicoIds\":[" + servico + "]}"));
        admin("/api/profissionais/" + ana + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"09:00\",\"fim\":\"12:00\"}").andExpect(status().isCreated());
        admin("/api/profissionais/" + carla + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"09:00\",\"fim\":\"10:00\"}").andExpect(status().isCreated());
    }

    private ResultActions consulta(String profissional) throws Exception {
        String p = profissional == null ? "" : "&profissional=" + profissional;
        return mvc.perform(get(URL + "?servico=" + servico + p + "&data=" + DIA));
    }

    @Test
    void publicoSemAutenticacaoAgregaProfissionais() throws Exception {
        consulta(null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(6)))
                .andExpect(jsonPath("$[0].inicio").value(DIA + "T09:00:00"))
                .andExpect(jsonPath("$[0].profissionalId").value(ana));
    }

    @Test
    void filtraPorProfissional() throws Exception {
        consulta(String.valueOf(carla)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].profissionalNome").value("Carla"));
    }

    @Test
    void agendamentoEBloqueioRemovemSlots() throws Exception {
        admin("/api/agendamentos", "{\"clienteId\":" + cliente + ",\"profissionalId\":" + ana
                + ",\"servicoId\":" + servico + ",\"inicio\":\"" + DIA + "T09:00:00\"}")
                .andExpect(status().isCreated());
        admin("/api/bloqueios", "{\"profissionalId\":" + ana + ",\"inicio\":\"" + DIA + "T11:00:00\",\"fim\":\""
                + DIA + "T12:00:00\",\"motivo\":\"Folga\"}").andExpect(status().isCreated());
        consulta(String.valueOf(ana)).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].inicio").value(DIA + "T10:00:00"));
    }

    @Test
    void bloqueioGeralRemoveDeTodos() throws Exception {
        admin("/api/bloqueios", "{\"inicio\":\"" + DIA + "T00:00:00\",\"fim\":\"" + DIA
                + "T23:59:00\",\"motivo\":\"Feriado\"}").andExpect(status().isCreated());
        consulta(null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void proximoDiaComVagaPulaDiasSemAtendimento() throws Exception {
        // terça 2099-01-06 não tem faixa; a próxima segunda é 2099-01-12
        mvc.perform(get(URL + "/proximo?servico=" + servico + "&data=2099-01-06"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value("2099-01-12"));
        mvc.perform(get(URL + "/proximo?servico=" + servico + "&data=" + DIA))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data").value(DIA));
    }

    @Test
    void proximoDiaSemVagaRetorna204() throws Exception {
        long sozinho = id(admin("/api/servicos", "{\"nome\":\"Sem agenda\",\"duracaoMinutos\":30,\"preco\":10.00}"));
        mvc.perform(get(URL + "/proximo?servico=" + sozinho + "&data=" + DIA))
                .andExpect(status().isNoContent());
    }

    @Test
    void erros() throws Exception {
        mvc.perform(get(URL + "?servico=999999&data=" + DIA)).andExpect(status().isNotFound());
        consulta("999999").andExpect(status().isNotFound());
        mvc.perform(get(URL + "?servico=" + servico)).andExpect(status().isBadRequest());
        long outro = id(admin("/api/servicos", "{\"nome\":\"Barba\",\"duracaoMinutos\":30,\"preco\":20.00}"));
        mvc.perform(get(URL + "?servico=" + outro + "&profissional=" + ana + "&data=" + DIA))
                .andExpect(status().isUnprocessableEntity());
    }
}

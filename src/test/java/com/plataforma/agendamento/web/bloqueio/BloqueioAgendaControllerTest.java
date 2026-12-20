package com.plataforma.agendamento.web.bloqueio;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes de integração da API {@code /api/bloqueios} e da regra de bloqueio em agendamentos e remarcações.
 * 2099-01-05 é uma segunda-feira.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
@Transactional
class BloqueioAgendaControllerTest {

    private static final String BASE = "/api/bloqueios";
    private static final String AGENDAMENTOS = "/api/agendamentos";
    private static final String SEGUNDA = "2099-01-05T";

    @Autowired
    private MockMvc mvc;

    private long cliente;
    private long servico;
    private long ana;
    private long carla;

    private long id(ResultActions r) throws Exception {
        String body = r.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions putJson(String url, String json) throws Exception {
        return mvc.perform(put(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @BeforeEach
    void dados() throws Exception {
        cliente = id(postJson("/api/clientes",
                "{\"nome\":\"Bia\",\"email\":\"bia.blq@ex.com\",\"telefone\":\"11999990000\"}"));
        servico = id(postJson("/api/servicos", "{\"nome\":\"Manicure\",\"duracaoMinutos\":60,\"preco\":45.00}"));
        ana = id(postJson("/api/profissionais",
                "{\"nome\":\"Ana\",\"email\":\"ana.blq@ex.com\",\"servicoIds\":[" + servico + "]}"));
        carla = id(postJson("/api/profissionais",
                "{\"nome\":\"Carla\",\"email\":\"carla.blq@ex.com\",\"servicoIds\":[" + servico + "]}"));
        for (long p : new long[]{ana, carla}) {
            postJson("/api/profissionais/" + p + "/horarios",
                    "{\"diaSemana\":\"MONDAY\",\"inicio\":\"08:00\",\"fim\":\"18:00\"}")
                    .andExpect(status().isCreated());
        }
    }

    private String agendamentoJson(long profissionalId, String inicio) {
        return "{\"clienteId\":" + cliente + ",\"profissionalId\":" + profissionalId
                + ",\"servicoId\":" + servico + ",\"inicio\":\"" + inicio + "\"}";
    }

    private ResultActions remarcar(long agendamentoId, String novoInicio) throws Exception {
        return mvc.perform(patch(AGENDAMENTOS + "/" + agendamentoId + "/remarcar")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"inicio\":\"" + novoInicio + "\"}"));
    }

    @Test
    void crudCompletoBloqueioGeralEPorProfissional() throws Exception {
        long folgaId = id(postJson(BASE, "{\"profissionalId\":" + ana + ",\"inicio\":\"" + SEGUNDA + "14:00\","
                + "\"fim\":\"" + SEGUNDA + "16:00\",\"motivo\":\" Folga \"}")
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.profissionalId").value(ana))
                .andExpect(jsonPath("$.motivo").value("Folga")));

        long feriadoId = id(postJson(BASE, "{\"inicio\":\"" + SEGUNDA + "08:00\","
                + "\"fim\":\"" + SEGUNDA + "12:00\",\"motivo\":\"Feriado\"}")
                .andExpect(jsonPath("$.profissionalId").value(nullValue()))
                .andExpect(jsonPath("$.motivo").value("Feriado")));

        mvc.perform(get(BASE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(feriadoId))
                .andExpect(jsonPath("$[1].id").value(folgaId));

        mvc.perform(get(BASE + "/" + folgaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profissionalId").value(ana));

        putJson(BASE + "/" + folgaId, "{\"inicio\":\"" + SEGUNDA + "13:00\","
                + "\"fim\":\"" + SEGUNDA + "17:00\",\"motivo\":\"Férias\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profissionalId").value(nullValue()))
                .andExpect(jsonPath("$.motivo").value("Férias"))
                .andExpect(jsonPath("$.inicio").value(SEGUNDA + "13:00:00"));

        mvc.perform(delete(BASE + "/" + folgaId)).andExpect(status().isNoContent());
        mvc.perform(get(BASE + "/" + folgaId)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Bloqueio de agenda não encontrado: " + folgaId));
    }

    @Test
    void validacoesENaoEncontrado() throws Exception {
        postJson(BASE, "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.inicio").exists())
                .andExpect(jsonPath("$.campos.fim").exists())
                .andExpect(jsonPath("$.campos.motivo").exists());

        postJson(BASE, "{\"inicio\":\"" + SEGUNDA + "12:00\",\"fim\":\"" + SEGUNDA + "12:00\",\"motivo\":\"Folga\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O fim do bloqueio deve ser posterior ao início"));

        postJson(BASE, "{\"inicio\":\"" + SEGUNDA + "14:00\",\"fim\":\"" + SEGUNDA + "12:00\",\"motivo\":\"Folga\"}")
                .andExpect(status().isBadRequest());

        postJson(BASE, "{\"profissionalId\":999,\"inicio\":\"" + SEGUNDA + "10:00\","
                + "\"fim\":\"" + SEGUNDA + "12:00\",\"motivo\":\"Folga\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Profissional inexistente: 999"));

        mvc.perform(get(BASE + "/999")).andExpect(status().isNotFound());
        putJson(BASE + "/999", "{\"inicio\":\"" + SEGUNDA + "10:00\",\"fim\":\"" + SEGUNDA + "12:00\","
                + "\"motivo\":\"Folga\"}").andExpect(status().isNotFound());
        mvc.perform(delete(BASE + "/999")).andExpect(status().isNotFound());
    }

    @Test
    void bloqueioPorProfissionalRecusaAgendamentoERemarcacaoCom409() throws Exception {
        long bloqueioId = id(postJson(BASE, "{\"profissionalId\":" + ana + ",\"inicio\":\"" + SEGUNDA + "10:00\","
                + "\"fim\":\"" + SEGUNDA + "12:00\",\"motivo\":\"Folga da Ana\"}"));

        // Sobreposição parcial e total para Ana -> 409
        postJson(AGENDAMENTOS, agendamentoJson(ana, SEGUNDA + "09:30"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        postJson(AGENDAMENTOS, agendamentoJson(ana, SEGUNDA + "10:00"))
                .andExpect(status().isConflict());
        postJson(AGENDAMENTOS, agendamentoJson(ana, SEGUNDA + "11:30"))
                .andExpect(status().isConflict());

        // Horários adjacentes (termina às 10:00 ou começa às 12:00) são permitidos
        long agendamentoAna = id(postJson(AGENDAMENTOS, agendamentoJson(ana, SEGUNDA + "09:00")));
        postJson(AGENDAMENTOS, agendamentoJson(ana, SEGUNDA + "12:00")).andExpect(status().isCreated());

        // Outro profissional não é afetado pelo bloqueio individual
        postJson(AGENDAMENTOS, agendamentoJson(carla, SEGUNDA + "10:00")).andExpect(status().isCreated());

        // Remarcação de Ana para dentro do bloqueio -> 409
        remarcar(agendamentoAna, SEGUNDA + "10:30")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // Remover o bloqueio libera remarcação e novos agendamentos
        mvc.perform(delete(BASE + "/" + bloqueioId)).andExpect(status().isNoContent());
        remarcar(agendamentoAna, SEGUNDA + "10:30").andExpect(status().isOk());
    }

    @Test
    void bloqueioGeralRecusaAgendamentoERemarcacaoParaTodosProfissionais() throws Exception {
        long agendamentoCarla = id(postJson(AGENDAMENTOS, agendamentoJson(carla, SEGUNDA + "08:00")));

        postJson(BASE, "{\"inicio\":\"" + SEGUNDA + "10:00\",\"fim\":\"" + SEGUNDA + "15:00\","
                + "\"motivo\":\"Feriado\"}").andExpect(status().isCreated());

        postJson(AGENDAMENTOS, agendamentoJson(ana, SEGUNDA + "10:00")).andExpect(status().isConflict());
        postJson(AGENDAMENTOS, agendamentoJson(carla, SEGUNDA + "11:00")).andExpect(status().isConflict());
        remarcar(agendamentoCarla, SEGUNDA + "14:30").andExpect(status().isConflict());
        remarcar(agendamentoCarla, SEGUNDA + "15:00").andExpect(status().isOk());
    }

    @Test
    void exigeAutenticacaoEPapelAdmin() throws Exception {
        mvc.perform(get(BASE).with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE).with(oauth2Login().authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isForbidden());
    }
}

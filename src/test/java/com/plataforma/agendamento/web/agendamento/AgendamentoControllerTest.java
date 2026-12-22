package com.plataforma.agendamento.web.agendamento;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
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
    private static final String PROXIMA_SEGUNDA = "2099-01-12T";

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
        return req(profissional, servicoId, inicio);
    }

    private String req(long profissionalId, long servicoId, String inicio) {
        return "{\"clienteId\":" + cliente + ",\"profissionalId\":" + profissionalId + ",\"servicoId\":" + servicoId
                + ",\"inicio\":\"" + inicio + "\"}";
    }

    @Test
    void criaListaBuscaECancela() throws Exception {
        long id = id(postJson(BASE, req(servico, SEGUNDA + "09:00"))
                .andExpect(jsonPath("$.fim").value(SEGUNDA + "10:00:00"))
                .andExpect(jsonPath("$.status").value("AGENDADO")));
        mvc.perform(get(BASE)).andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.totalElementos").value(1))
                .andExpect(jsonPath("$.totalPaginas").value(1));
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
        mvc.perform(patch(BASE + "/999/concluir")).andExpect(status().isNotFound());
        mvc.perform(patch(BASE + "/999/nao-compareceu")).andExpect(status().isNotFound());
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
        mvc.perform(patch(BASE + "/" + id + "/concluir")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("Não é possível concluir um agendamento com status CANCELADO"));
        mvc.perform(patch(BASE + "/" + id + "/nao-compareceu")).andExpect(status().isConflict());
        remarcar(id, SEGUNDA + "10:00").andExpect(status().isConflict());
        remarcar(999, SEGUNDA + "10:00").andExpect(status().isNotFound());
        mvc.perform(patch(BASE + "/" + id + "/remarcar").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.campos.inicio").exists());
    }

    @Test
    void concluirEMarcarNaoCompareceuEValidarTransicoes() throws Exception {
        long a = id(postJson(BASE, req(servico, SEGUNDA + "08:00")));
        long b = id(postJson(BASE, req(servico, SEGUNDA + "09:00")));

        mvc.perform(patch(BASE + "/" + a + "/concluir")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONCLUIDO"));
        mvc.perform(patch(BASE + "/" + a + "/concluir")).andExpect(status().isConflict());
        mvc.perform(patch(BASE + "/" + a + "/cancelar")).andExpect(status().isConflict());
        mvc.perform(patch(BASE + "/" + a + "/nao-compareceu")).andExpect(status().isConflict());
        remarcar(a, SEGUNDA + "10:00").andExpect(status().isConflict());

        mvc.perform(patch(BASE + "/" + b + "/nao-compareceu")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NAO_COMPARECEU"));
        mvc.perform(patch(BASE + "/" + b + "/nao-compareceu")).andExpect(status().isConflict());
        mvc.perform(patch(BASE + "/" + b + "/concluir")).andExpect(status().isConflict());
        mvc.perform(patch(BASE + "/" + b + "/cancelar")).andExpect(status().isConflict());
        remarcar(b, SEGUNDA + "10:00").andExpect(status().isConflict());
    }

    @Test
    void listaComFiltrosEPaginacao() throws Exception {
        long outraProf = id(postJson("/api/profissionais",
                "{\"nome\":\"Carla\",\"email\":\"carla@ex.com\",\"servicoIds\":[" + outroServico + "]}"));
        postJson("/api/profissionais/" + outraProf + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"08:00\",\"fim\":\"12:00\"}")
                .andExpect(status().isCreated());

        long a1 = id(postJson(BASE, req(profissional, servico, SEGUNDA + "08:00")));
        long a2 = id(postJson(BASE, req(profissional, servico, SEGUNDA + "09:00")));
        id(postJson(BASE, req(outraProf, outroServico, SEGUNDA + "10:00")));
        id(postJson(BASE, req(profissional, servico, PROXIMA_SEGUNDA + "08:00")));

        mvc.perform(patch(BASE + "/" + a1 + "/concluir")).andExpect(status().isOk());
        mvc.perform(patch(BASE + "/" + a2 + "/cancelar")).andExpect(status().isOk());

        // Filtro por dia único
        mvc.perform(get(BASE).param("data", "2099-01-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(3)))
                .andExpect(jsonPath("$.totalElementos").value(3));

        // Filtro por período (ambas as pontas, só início, só fim)
        mvc.perform(get(BASE).param("dataInicio", "2099-01-05").param("dataFim", "2099-01-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElementos").value(4));
        mvc.perform(get(BASE).param("dataInicio", "2099-01-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].inicio").value(PROXIMA_SEGUNDA + "08:00:00"));
        mvc.perform(get(BASE).param("dataFim", "2099-01-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(3)));

        // Filtro por profissional e por status
        mvc.perform(get(BASE).param("profissionalId", String.valueOf(outraProf)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].profissionalId").value(outraProf));
        mvc.perform(get(BASE).param("status", "CONCLUIDO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(a1));

        // Combinação de filtros + paginação
        mvc.perform(get(BASE)
                        .param("data", "2099-01-05")
                        .param("profissionalId", String.valueOf(profissional))
                        .param("pagina", "0")
                        .param("tamanho", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(a1))
                .andExpect(jsonPath("$.pagina").value(0))
                .andExpect(jsonPath("$.tamanho").value(1))
                .andExpect(jsonPath("$.totalElementos").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(2));

        mvc.perform(get(BASE)
                        .param("data", "2099-01-05")
                        .param("profissionalId", String.valueOf(profissional))
                        .param("pagina", "1")
                        .param("tamanho", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].id").value(a2));
    }

    @Test
    void filtrosEPaginacaoInvalidosRetornam400() throws Exception {
        mvc.perform(get(BASE).param("data", "2099-01-05").param("dataInicio", "2099-01-05"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("data", "2099-01-05").param("dataFim", "2099-01-06"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("dataInicio", "2099-01-10").param("dataFim", "2099-01-05"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("pagina", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("tamanho", "0")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("tamanho", "101")).andExpect(status().isBadRequest());
        mvc.perform(get(BASE).param("status", "INEXISTENTE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.status").exists());
        mvc.perform(get(BASE).param("data", "data-invalida"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.data").exists());
    }

    @Test
    void resumoDoDiaConsolidaContagensEReceitas() throws Exception {
        long outraProf = id(postJson("/api/profissionais",
                "{\"nome\":\"Carla\",\"email\":\"carla@ex.com\",\"servicoIds\":[" + outroServico + "]}"));
        postJson("/api/profissionais/" + outraProf + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"08:00\",\"fim\":\"12:00\"}")
                .andExpect(status().isCreated());

        long concluido = id(postJson(BASE, req(profissional, servico, SEGUNDA + "08:00")));
        long cancelado = id(postJson(BASE, req(profissional, servico, SEGUNDA + "09:00")));
        long faltou = id(postJson(BASE, req(profissional, servico, SEGUNDA + "10:00")));
        id(postJson(BASE, req(profissional, servico, SEGUNDA + "11:00")));
        id(postJson(BASE, req(outraProf, outroServico, SEGUNDA + "08:00")));

        mvc.perform(patch(BASE + "/" + concluido + "/concluir")).andExpect(status().isOk());
        mvc.perform(patch(BASE + "/" + cancelado + "/cancelar")).andExpect(status().isOk());
        mvc.perform(patch(BASE + "/" + faltou + "/nao-compareceu")).andExpect(status().isOk());

        // Resumo geral do dia: 2 AGENDADO (50 + 30), 1 CONCLUIDO (50), 1 CANCELADO, 1 NAO_COMPARECEU
        mvc.perform(get(BASE + "/resumo-dia").param("data", "2099-01-05"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("2099-01-05"))
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.agendados").value(2))
                .andExpect(jsonPath("$.concluidos").value(1))
                .andExpect(jsonPath("$.cancelados").value(1))
                .andExpect(jsonPath("$.naoCompareceram").value(1))
                .andExpect(jsonPath("$.receitaPrevista").value(130.00))
                .andExpect(jsonPath("$.receitaRealizada").value(50.00));

        // Resumo filtrado por profissional
        mvc.perform(get(BASE + "/resumo-dia")
                        .param("data", "2099-01-05")
                        .param("profissionalId", String.valueOf(outraProf)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.agendados").value(1))
                .andExpect(jsonPath("$.concluidos").value(0))
                .andExpect(jsonPath("$.receitaPrevista").value(30.00))
                .andExpect(jsonPath("$.receitaRealizada").value(0.00));

        // Dia vazio
        mvc.perform(get(BASE + "/resumo-dia").param("data", "2099-01-19"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.receitaPrevista").value(0.00))
                .andExpect(jsonPath("$.receitaRealizada").value(0.00));

        // Sem data: usa hoje
        mvc.perform(get(BASE + "/resumo-dia"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data")
                        .value(LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).toString()));
    }

    @Test
    void rotasAdministrativasExigemLoginEPapelAdmin() throws Exception {
        mvc.perform(get(BASE + "/resumo-dia").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(patch(BASE + "/1/concluir").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get(BASE + "/resumo-dia").with(user("cli").roles("CLIENTE"))).andExpect(status().isForbidden());
        mvc.perform(patch(BASE + "/1/concluir").with(user("cli").roles("CLIENTE"))).andExpect(status().isForbidden());
    }
}

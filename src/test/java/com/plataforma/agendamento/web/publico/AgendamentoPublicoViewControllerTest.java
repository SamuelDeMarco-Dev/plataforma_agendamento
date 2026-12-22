package com.plataforma.agendamento.web.publico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.jayway.jsonpath.JsonPath;
import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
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
 * Testes MVC da página pública {@code /agendar}, ativos estáticos e fluxo completo sem login.
 * 2099-01-05 é uma segunda-feira.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AgendamentoPublicoViewControllerTest {

    private static final String DIA = "2099-01-05";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ServicoService servicoService;

    @Autowired
    private RateLimiterPorIp rateLimiter;

    private long servicoAtivo;
    private long servicoInativo;
    private long profissionalAna;
    private long profissionalBia;

    private ResultActions adminPost(String url, String json) throws Exception {
        return mvc.perform(post(url).with(user("adm").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long id(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @BeforeEach
    void prepararDados() throws Exception {
        rateLimiter.limpar();
        servicoAtivo = id(adminPost("/api/servicos",
                "{\"nome\":\"Manicure Gel\",\"descricao\":\"Esmaltação em gel\",\"duracaoMinutos\":60,"
                        + "\"preco\":75.50,\"ativo\":true}"));
        servicoInativo = id(adminPost("/api/servicos",
                "{\"nome\":\"Serviço Desativado\",\"duracaoMinutos\":30,\"preco\":30.00,\"ativo\":false}"));

        profissionalAna = id(adminPost("/api/profissionais",
                "{\"nome\":\"Ana Paula\",\"email\":\"ana.privado@ex.com\",\"ativo\":true,"
                        + "\"servicoIds\":[" + servicoAtivo + "]}"));
        profissionalBia = id(adminPost("/api/profissionais",
                "{\"nome\":\"Bia Costa\",\"email\":\"bia.privado@ex.com\",\"ativo\":true,"
                        + "\"servicoIds\":[" + servicoAtivo + "]}"));
        adminPost("/api/profissionais",
                "{\"nome\":\"Inativa Silva\",\"email\":\"inativa@ex.com\",\"ativo\":false,"
                        + "\"servicoIds\":[" + servicoAtivo + "]}")
                .andExpect(status().isCreated());

        adminPost("/api/profissionais/" + profissionalAna + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"09:00\",\"fim\":\"11:00\"}")
                .andExpect(status().isCreated());
        adminPost("/api/profissionais/" + profissionalBia + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"10:00\",\"fim\":\"12:00\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void exibePaginaPublicaSemAutenticacaoComServicosEProfissionaisAtivosSemExporEmails() throws Exception {
        mvc.perform(get("/agendar"))
                .andExpect(status().isOk())
                .andExpect(view().name("publico/agendar"))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(model().attributeExists("servicos", "profissionais", "dias", "hoje", "dataSelecionada"))
                .andExpect(model().attribute("dias", hasSize(14)))
                .andExpect(content().string(containsString("Agende seu horário")))
                .andExpect(content().string(containsString("Manicure Gel")))
                .andExpect(content().string(containsString("R$ 75,50")))
                .andExpect(content().string(containsString("1h")))
                .andExpect(content().string(not(containsString("Serviço Desativado"))))
                .andExpect(content().string(containsString("Qualquer profissional")))
                .andExpect(content().string(containsString("Ana Paula")))
                .andExpect(content().string(containsString("Bia Costa")))
                .andExpect(content().string(not(containsString("Inativa Silva"))))
                .andExpect(content().string(not(containsString("ana.privado@ex.com"))))
                .andExpect(content().string(not(containsString("bia.privado@ex.com"))))
                .andExpect(content().string(not(containsString("/css/admin.css"))))
                .andExpect(content().string(containsString("/css/tokens.css")))
                .andExpect(content().string(containsString("/css/base.css")))
                .andExpect(content().string(containsString("/css/agendar.css")))
                .andExpect(content().string(containsString("/js/agendar.js")));
    }

    @Test
    void preCarregaHorariosDisponiveisQuandoServicoEDataInformadosComESemProfissional() throws Exception {
        // Sem profissional: agrega Ana (09:00, 09:30, 10:00) e Bia (10:00, 10:30, 11:00)
        mvc.perform(get("/agendar")
                        .param("servico", String.valueOf(servicoAtivo))
                        .param("data", DIA))
                .andExpect(status().isOk())
                .andExpect(view().name("publico/agendar"))
                .andExpect(model().attribute("servicoSelecionadoId", servicoAtivo))
                .andExpect(model().attribute("dataSelecionada", LocalDate.parse(DIA)))
                .andExpect(model().attribute("horarios", hasSize(6)))
                .andExpect(content().string(containsString("09:00")))
                .andExpect(content().string(containsString("11:00")));

        // Com profissional específico: apenas Ana (09:00, 09:30, 10:00)
        mvc.perform(get("/agendar")
                        .param("servico", String.valueOf(servicoAtivo))
                        .param("profissional", String.valueOf(profissionalAna))
                        .param("data", DIA))
                .andExpect(status().isOk())
                .andExpect(model().attribute("profissionalSelecionadoId", profissionalAna))
                .andExpect(model().attribute("horarios", hasSize(3)))
                .andExpect(content().string(containsString("09:00")));
    }

    @Test
    void trataParametrosInvalidosNaQueryComMensagemAmigavelSemErro500() throws Exception {
        mvc.perform(get("/agendar").param("data", "data-invalida"))
                .andExpect(status().isOk())
                .andExpect(view().name("publico/agendar"))
                .andExpect(model().attribute("erroConsulta", containsString("Data inválida")));

        mvc.perform(get("/agendar").param("servico", "999999").param("data", DIA))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroConsulta"))
                .andExpect(model().attribute("horarios", hasSize(0)));

        mvc.perform(get("/agendar").param("servico", String.valueOf(servicoInativo)).param("data", DIA))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erroConsulta", containsString("inativo")));

        mvc.perform(get("/agendar")
                        .param("servico", String.valueOf(servicoAtivo))
                        .param("profissional", "999999")
                        .param("data", DIA))
                .andExpect(status().isOk())
                .andExpect(model().attribute("erroConsulta", containsString("Profissional não encontrado")));
    }

    @Test
    void exibeEstadoVazioQuandoNaoHaServicosAtivos() throws Exception {
        for (Servico s : servicoService.listar()) {
            if (s.isAtivo()) {
                servicoService.atualizar(s.getId(), s.getNome(), s.getDescricao(),
                        s.getDuracaoMinutos(), s.getPreco(), false);
            }
        }

        mvc.perform(get("/agendar"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("servicos", hasSize(0)))
                .andExpect(content().string(containsString("Nenhum serviço disponível no momento")));
    }

    @Test
    void serveAssetsEstaticosPublicosSemAutenticacao() throws Exception {
        mvc.perform(get("/css/tokens.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("--cor-destaque")));

        mvc.perform(get("/css/base.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(".ds-pagina")));

        mvc.perform(get("/css/agendar.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(".booking-shell")));

        mvc.perform(get("/js/agendar.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/publico/horarios")))
                .andExpect(content().string(containsString("/api/publico/agendamentos")));
    }

    @Test
    void fluxoPublicoCompletoDaPaginaAteConfirmacaoViaApi() throws Exception {
        mvc.perform(get("/agendar")).andExpect(status().isOk());

        String slotsBody = mvc.perform(get("/api/publico/horarios")
                        .param("servico", String.valueOf(servicoAtivo))
                        .param("data", DIA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].inicio").value(DIA + "T09:00:00"))
                .andReturn().getResponse().getContentAsString();

        Number profId = JsonPath.read(slotsBody, "$[0].profissionalId");
        String inicio = JsonPath.read(slotsBody, "$[0].inicio");

        String payload = "{\"nome\":\"Maria Oliveira\",\"whatsapp\":\"+5511988887777\","
                + "\"servicoId\":" + servicoAtivo + ",\"profissionalId\":" + profId.longValue()
                + ",\"inicio\":\"" + inicio + "\"}";

        mvc.perform(post("/api/publico/agendamentos")
                        .with(req -> {
                            req.setRemoteAddr("203.0.113.88");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteNome").value("Maria Oliveira"))
                .andExpect(jsonPath("$.status").value("AGENDADO"));

        // 09:00 de Ana não está mais livre após a confirmação
        mvc.perform(get("/api/publico/horarios")
                        .param("servico", String.valueOf(servicoAtivo))
                        .param("profissional", String.valueOf(profissionalAna))
                        .param("data", DIA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].inicio").value(DIA + "T10:00:00"));
    }

    @Test
    void formataDuracaoPrecoEViewPublicaDeProfissional() {
        assertThat(ServicoPublicoView.formatarDuracao(45)).isEqualTo("45 min");
        assertThat(ServicoPublicoView.formatarDuracao(60)).isEqualTo("1h");
        assertThat(ServicoPublicoView.formatarDuracao(90)).isEqualTo("1h 30min");
        assertThat(ServicoPublicoView.formatarPreco(new BigDecimal("50.00"))).isEqualTo("R$ 50,00");

        ProfissionalPublicoView vazio = ProfissionalPublicoView.de(
                new ProfissionalResponse(1L, "   ", "x@ex.com", true, Set.of(3L, 1L)));
        assertThat(vazio.inicial()).isEqualTo("?");
        assertThat(vazio.servicoIdsCsv()).isEqualTo("1,3");

        List<DiaOpcaoView> dias = DiaOpcaoView.proximosDias(LocalDate.of(2099, 1, 5), 7);
        assertThat(dias).hasSize(7);
        assertThat(dias.get(0).hoje()).isTrue();
        assertThat(dias.get(0).diaSemanaCurto()).isEqualTo("Seg");
        assertThat(dias.get(0).mesCurto()).isEqualTo("Jan");
        assertThat(dias.get(6).hoje()).isFalse();
        assertThat(dias.get(6).diaSemanaCurto()).isEqualTo("Dom");
    }

    @Test
    void raizRedirecionaParaPaginaPublicaSemLogin() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", "/agendar"));
    }
}

package com.plataforma.agendamento.web.publico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.jayway.jsonpath.JsonPath;
import com.plataforma.agendamento.application.agendamento.AgendamentoService;
import com.plataforma.agendamento.application.agendamento.AutoatendimentoService;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes de integração do autoatendimento do cliente por token ({@code /agendamento/{token}} e
 * {@code /api/publico/agendamentos/{token}/**}). 2099-01-05 é uma segunda-feira.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AutoatendimentoControllerTest {

    private static final String DIA = "2099-01-05";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AgendamentoService agendamentoService;

    @Autowired
    private AutoatendimentoService autoatendimentoService;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ProfissionalRepository profissionalRepository;

    @Autowired
    private ServicoRepository servicoRepository;

    @Autowired
    private EstabelecimentoService estabelecimentoService;

    @Autowired
    private RateLimiterPorIp rateLimiterPorIp;

    @Autowired
    private RateLimitAutoatendimentoInterceptor rateLimitAutoatendimentoInterceptor;

    @Autowired
    private Clock clock;

    private long servicoId;
    private long profissionalId;

    private ResultActions adminPost(String url, String json) throws Exception {
        return mvc.perform(post(url).with(user("adm").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long id(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private Agendamento criarAgendamento(LocalDateTime inicio) {
        return agendamentoService.criarPublico("Maria Silva", "+5511999990000", profissionalId, servicoId, inicio);
    }

    @BeforeEach
    void prepararDados() throws Exception {
        rateLimiterPorIp.limpar();
        rateLimitAutoatendimentoInterceptor.limpar();
        estabelecimentoService.atualizarAntecedenciaMinima(Estabelecimento.PADRAO_ANTECEDENCIA_MINIMA_HORAS);

        servicoId = id(adminPost("/api/servicos", "{\"nome\":\"Manicure\",\"duracaoMinutos\":60,\"preco\":50.00}"));
        profissionalId = id(adminPost("/api/profissionais",
                "{\"nome\":\"Ana\",\"email\":\"ana.auto@ex.com\",\"servicoIds\":[" + servicoId + "]}"));
        adminPost("/api/profissionais/" + profissionalId + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"09:00\",\"fim\":\"18:00\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void geraTokensPublicosUnicosENaoAdivinhaveis() {
        Agendamento primeiro = criarAgendamento(LocalDateTime.parse(DIA + "T09:00:00"));
        Agendamento segundo = criarAgendamento(LocalDateTime.parse(DIA + "T10:00:00"));

        assertThat(primeiro.getTokenPublico()).hasSizeGreaterThanOrEqualTo(32);
        assertThat(segundo.getTokenPublico()).hasSizeGreaterThanOrEqualTo(32);
        assertThat(primeiro.getTokenPublico()).isNotEqualTo(segundo.getTokenPublico());
    }

    @Test
    void paginaPublicaExibeResumoSemExporEmailsERetorna404ParaTokenInvalido() throws Exception {
        Agendamento ag = criarAgendamento(LocalDateTime.parse(DIA + "T09:00:00"));

        mvc.perform(get("/agendamento/" + ag.getTokenPublico()))
                .andExpect(status().isOk())
                .andExpect(view().name("publico/agendamento"))
                .andExpect(content().string(containsString("Seu agendamento")))
                .andExpect(content().string(containsString("Manicure")))
                .andExpect(content().string(containsString("Ana")))
                .andExpect(content().string(containsString("Maria Silva")))
                .andExpect(content().string(containsString("05/01/2099")))
                .andExpect(content().string(containsString("09:00")))
                .andExpect(content().string(containsString("Remarcar horário")))
                .andExpect(content().string(containsString("Cancelar agendamento")))
                .andExpect(content().string(not(containsString("ana.auto@ex.com"))));

        mvc.perform(get("/agendamento/token-inexistente-xyz"))
                .andExpect(status().isNotFound())
                .andExpect(view().name("publico/agendamento"))
                .andExpect(content().string(containsString("Agendamento não encontrado")));
    }

    @Test
    void apiConsultaResumoEHorariosParaRemarcacaoIgnorandoProprioSlot() throws Exception {
        Agendamento ag = criarAgendamento(LocalDateTime.parse(DIA + "T09:00:00"));
        // Outro agendamento das 11:00 às 12:00 deve bloquear 10:30 e 11:00
        agendamentoService.criarPublico("Carla", "+5511988881111", profissionalId, servicoId,
                LocalDateTime.parse(DIA + "T11:00:00"));

        mvc.perform(get("/api/publico/agendamentos/" + ag.getTokenPublico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenPublico").value(ag.getTokenPublico()))
                .andExpect(jsonPath("$.clienteNome").value("Maria Silva"))
                .andExpect(jsonPath("$.servicoNome").value("Manicure"))
                .andExpect(jsonPath("$.profissionalNome").value("Ana"))
                .andExpect(jsonPath("$.status").value("AGENDADO"))
                .andExpect(jsonPath("$.podeAlterar").value(true))
                .andExpect(jsonPath("$.antecedenciaMinimaHoras").value(2));

        // 09:00 (atual) excluído; 09:30 e 10:00 livres pois o próprio agendamento (09:00-10:00) é ignorado
        String body = mvc.perform(get("/api/publico/agendamentos/" + ag.getTokenPublico() + "/horarios")
                        .param("data", DIA))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<String> inicios = JsonPath.read(body, "$[*].inicio");
        assertThat(inicios)
                .doesNotContain(DIA + "T09:00:00")
                .contains(DIA + "T09:30:00", DIA + "T10:00:00", DIA + "T12:00:00")
                .doesNotContain(DIA + "T10:30:00", DIA + "T11:00:00");

        // Próxima data com vaga a partir do domingo anterior (2099-01-04) aponta para segunda (2099-01-05)
        mvc.perform(get("/api/publico/agendamentos/" + ag.getTokenPublico() + "/horarios/proximo")
                        .param("data", "2099-01-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(DIA));

        // Token inexistente -> 404 sem ecoar o token
        mvc.perform(get("/api/publico/agendamentos/token-secreto-invalido"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Agendamento não encontrado"));
    }

    @Test
    void proximoRetorna204QuandoNaoHaVagasNaJanela() throws Exception {
        long servicoSemHorario = id(adminPost("/api/servicos",
                "{\"nome\":\"Spa\",\"duracaoMinutos\":60,\"preco\":90.00}"));
        long profSemHorario = id(adminPost("/api/profissionais",
                "{\"nome\":\"Bia\",\"email\":\"bia.sem@ex.com\",\"servicoIds\":[" + servicoSemHorario + "]}"));
        long horarioTemp = id(adminPost("/api/profissionais/" + profSemHorario + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"09:00\",\"fim\":\"10:00\"}"));
        Agendamento ag = agendamentoService.criarPublico("Lu", "+5511977770000", profSemHorario,
                servicoSemHorario, LocalDateTime.parse(DIA + "T09:00:00"));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/profissionais/" + profSemHorario + "/horarios/" + horarioTemp)
                        .with(user("adm").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/publico/agendamentos/" + ag.getTokenPublico() + "/horarios/proximo")
                        .param("data", DIA))
                .andExpect(status().isNoContent());
    }

    @Test
    void remarcaECancelaPorTokenRespeitandoRegrasEConflitos() throws Exception {
        Agendamento ag = criarAgendamento(LocalDateTime.parse(DIA + "T09:00:00"));
        agendamentoService.criarPublico("Outra", "+5511977771111", profissionalId, servicoId,
                LocalDateTime.parse(DIA + "T12:00:00"));
        adminPost("/api/bloqueios", "{\"profissionalId\":" + profissionalId + ",\"inicio\":\"" + DIA
                + "T14:00:00\",\"fim\":\"" + DIA + "T15:00:00\",\"motivo\":\"Almoço\"}")
                .andExpect(status().isCreated());

        // Remarcar para o mesmo horário -> 422
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/remarcar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + DIA + "T09:00:00\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Conflito com outro agendamento -> 409
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/remarcar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + DIA + "T12:00:00\"}"))
                .andExpect(status().isConflict());

        // Conflito com bloqueio de agenda -> 409
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/remarcar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + DIA + "T14:00:00\"}"))
                .andExpect(status().isConflict());

        // Fora do horário de atendimento -> 422
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/remarcar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + DIA + "T19:00:00\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Sem campo início -> 400
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/remarcar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.inicio").exists());

        // Remarcação válida sobrepondo o antigo próprio horário (09:00 -> 09:30) -> 200
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/remarcar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + DIA + "T09:30:00\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inicio").value(DIA + "T09:30:00"))
                .andExpect(jsonPath("$.fim").value(DIA + "T10:30:00"))
                .andExpect(jsonPath("$.status").value("AGENDADO"));

        // Cancelamento válido -> 200
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/cancelar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"))
                .andExpect(jsonPath("$.podeAlterar").value(false))
                .andExpect(jsonPath("$.motivoBloqueio").value(containsString("cancelado")));

        // Cancelar ou remarcar novamente após cancelado -> 409
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/cancelar"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/remarcar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + DIA + "T15:00:00\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void respeitaAntecedenciaMinimaConfiguravelEAgendamentosJaIniciadosOuFinalizados() throws Exception {
        Cliente cliente = clienteRepository.save(new Cliente("Julia", null, "+5511966660000"));
        Profissional prof = profissionalRepository.findById(profissionalId).orElseThrow();
        Servico serv = servicoRepository.findById(servicoId).orElseThrow();

        // Agendamento daqui a 45 minutos: bloqueado quando antecedência mínima é 1 hora
        estabelecimentoService.atualizarAntecedenciaMinima(1);
        Agendamento proximo = agendamentoRepository.save(
                new Agendamento(cliente, prof, serv, LocalDateTime.now(clock).plusMinutes(45)));

        mvc.perform(get("/api/publico/agendamentos/" + proximo.getTokenPublico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podeAlterar").value(false))
                .andExpect(jsonPath("$.motivoBloqueio").value(containsString("1 hora")));

        mvc.perform(post("/api/publico/agendamentos/" + proximo.getTokenPublico() + "/cancelar"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensagem").value(containsString("1 hora")));

        mvc.perform(post("/api/publico/agendamentos/" + proximo.getTokenPublico() + "/remarcar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inicio\":\"" + DIA + "T10:00:00\"}"))
                .andExpect(status().isUnprocessableEntity());

        // Com antecedência mínima 0, pode cancelar até o início
        estabelecimentoService.atualizarAntecedenciaMinima(0);
        mvc.perform(post("/api/publico/agendamentos/" + proximo.getTokenPublico() + "/cancelar"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"));

        // Agendamento já iniciado / passado -> bloqueado mesmo com antecedência 0
        Agendamento passado = agendamentoRepository.save(
                new Agendamento(cliente, prof, serv, LocalDateTime.now(clock).minusMinutes(10)));
        mvc.perform(get("/api/publico/agendamentos/" + passado.getTokenPublico()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.podeAlterar").value(false))
                .andExpect(jsonPath("$.motivoBloqueio").value(containsString("começou ou passou")));
        mvc.perform(post("/api/publico/agendamentos/" + passado.getTokenPublico() + "/cancelar"))
                .andExpect(status().isUnprocessableEntity());

        // Concluído e não compareceu -> motivos específicos e 409
        Agendamento concluido = criarAgendamento(LocalDateTime.parse(DIA + "T15:00:00"));
        agendamentoService.concluir(concluido.getId());
        assertThat(autoatendimentoService.avaliarAlteracao(concluido).motivoBloqueio()).contains("concluído");

        Agendamento faltou = criarAgendamento(LocalDateTime.parse(DIA + "T16:00:00"));
        agendamentoService.marcarNaoCompareceu(faltou.getId());
        assertThat(autoatendimentoService.avaliarAlteracao(faltou).motivoBloqueio()).contains("não comparecimento");

        // Valida rejeição de antecedência negativa no domínio e token em branco
        assertThatThrownBy(() -> estabelecimentoService.atualizarAntecedenciaMinima(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> autoatendimentoService.buscarPorToken("   "))
                .hasMessage("Agendamento não encontrado");
        assertThat(agendamentoRepository.findById(proximo.getId()).orElseThrow().getStatus())
                .isEqualTo(StatusAgendamento.CANCELADO);
    }

    @Test
    void aplicaRateLimitPorIpNasConsultasEMutacoesDeAutoatendimento() throws Exception {
        Agendamento ag = criarAgendamento(LocalDateTime.parse(DIA + "T09:00:00"));
        String ipLeitura = "198.51.100.40";
        String ipOutro = "198.51.100.41";

        for (int i = 0; i < 30; i++) {
            mvc.perform(get("/agendamento/invalido-" + i).with(req -> {
                req.setRemoteAddr(ipLeitura);
                return req;
            })).andExpect(status().isNotFound());
        }

        mvc.perform(get("/agendamento/" + ag.getTokenPublico()).with(req -> {
            req.setRemoteAddr(ipLeitura);
            return req;
        }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));

        mvc.perform(get("/agendamento/" + ag.getTokenPublico()).with(req -> {
            req.setRemoteAddr(ipOutro);
            return req;
        })).andExpect(status().isOk());

        // Rate limit de mutações (POST): 10 por minuto por IP
        String ipMutacao = "198.51.100.50";
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/publico/agendamentos/inexistente/cancelar").with(req -> {
                req.setRemoteAddr(ipMutacao);
                return req;
            })).andExpect(status().isNotFound());
        }

        mvc.perform(post("/api/publico/agendamentos/" + ag.getTokenPublico() + "/cancelar").with(req -> {
            req.setRemoteAddr(ipMutacao);
            return req;
        }))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void serveScriptEstaticoDeAutoatendimentoSemLogin() throws Exception {
        mvc.perform(get("/js/agendamento.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/api/publico/agendamentos/")));
    }

    @Test
    void paginaComDataNoPassadoUsaHojeComoDataInicial() throws Exception {
        Cliente cliente = clienteRepository.save(new Cliente("Ana Passado", null, "+5511955550000"));
        Profissional prof = profissionalRepository.findById(profissionalId).orElseThrow();
        Servico serv = servicoRepository.findById(servicoId).orElseThrow();
        Agendamento passado = agendamentoRepository.save(
                new Agendamento(cliente, prof, serv, LocalDate.now(clock).minusDays(2).atTime(10, 0)));

        mvc.perform(get("/agendamento/" + passado.getTokenPublico()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("já começou ou passou")));
    }
}

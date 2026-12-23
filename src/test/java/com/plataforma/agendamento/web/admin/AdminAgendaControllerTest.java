package com.plataforma.agendamento.web.admin;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.plataforma.agendamento.domain.HorarioAtendimento;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.HorarioAtendimentoRepository;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.bloqueio.BloqueioAgendaRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Testes da visão de agenda: página {@code /admin/agenda}, API {@code /api/admin/agenda} e retorno das ações.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAgendaControllerTest {

    private static final LocalDate DIA = LocalDate.of(2026, 7, 6); // segunda-feira

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AgendamentoRepository agendamentoRepository;
    @Autowired
    private BloqueioAgendaRepository bloqueioRepository;
    @Autowired
    private HorarioAtendimentoRepository horarioRepository;
    @Autowired
    private ProfissionalRepository profissionalRepository;
    @Autowired
    private ServicoRepository servicoRepository;
    @Autowired
    private ClienteRepository clienteRepository;

    @BeforeEach
    @AfterEach
    void limpar() {
        agendamentoRepository.deleteAll();
        bloqueioRepository.deleteAll();
        horarioRepository.deleteAll();
        profissionalRepository.deleteAll();
        servicoRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    @Test
    void protegeAgendaEApiParaAdmin() throws Exception {
        mvc.perform(get("/admin/agenda")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/api/admin/agenda").param("inicio", "2026-07-06").param("fim", "2026-07-06"))
                .andExpect(status().is4xxClientError());
        mvc.perform(get("/api/admin/agenda").with(oauth2Login()
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void renderizaPaginaDaAgenda() throws Exception {
        mvc.perform(get("/admin/agenda"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/agenda"))
                .andExpect(model().attribute("abaAtiva", "agenda"))
                .andExpect(content().string(containsString("id=\"agenda-app\"")));
        mvc.perform(get("/admin/agenda").param("data", "2026-07-06"))
                .andExpect(model().attribute("dataInicial", DIA));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void apiRetornaAgendamentosBloqueiosEExpediente() throws Exception {
        Servico servico = servicoRepository.save(new Servico("Gel", null, 60, new BigDecimal("90.00"), true));
        Profissional ana = profissionalRepository.save(
                new Profissional("Ana", "ana.agenda@ex.com", true, Set.of(servico.getId())));
        Profissional bia = profissionalRepository.save(
                new Profissional("Bia", "bia.agenda@ex.com", true, Set.of(servico.getId())));
        horarioRepository.save(new HorarioAtendimento(ana, DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(17, 0)));
        Cliente cliente = clienteRepository.save(new Cliente("Carla", "carla.agenda@ex.com", "(11) 98888-1234"));
        Agendamento ativo = agendamentoRepository.save(new Agendamento(cliente, ana, servico, DIA.atTime(9, 0)));
        Agendamento cancelado = agendamentoRepository.save(new Agendamento(cliente, bia, servico, DIA.atTime(10, 0)));
        cancelado.cancelar();
        agendamentoRepository.save(cancelado);
        bloqueioRepository.save(new BloqueioAgenda(null, DIA.atTime(12, 0), DIA.atTime(13, 0), "Almoço"));
        bloqueioRepository.save(new BloqueioAgenda(bia, DIA.atTime(15, 0), DIA.atTime(16, 0), "Médico"));

        mvc.perform(get("/api/admin/agenda").param("inicio", "2026-07-06").param("fim", "2026-07-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profissionais", hasSize(2)))
                .andExpect(jsonPath("$.profissionais[?(@.nome=='Ana')].expediente[0].diaSemana").value(1))
                .andExpect(jsonPath("$.profissionais[?(@.nome=='Ana')].expediente[0].inicio").value("08:00"))
                .andExpect(jsonPath("$.agendamentos", hasSize(2)))
                .andExpect(jsonPath("$.agendamentos[0].id").value(ativo.getId()))
                .andExpect(jsonPath("$.agendamentos[0].inicio").value("2026-07-06T09:00"))
                .andExpect(jsonPath("$.agendamentos[0].status").value("AGENDADO"))
                .andExpect(jsonPath("$.agendamentos[0].waConfirmar", containsString("https://wa.me/")))
                .andExpect(jsonPath("$.agendamentos[1].status").value("CANCELADO"))
                .andExpect(jsonPath("$.agendamentos[1].waConfirmar").value(nullValue()))
                .andExpect(jsonPath("$.bloqueios", hasSize(2)))
                .andExpect(jsonPath("$.agora").exists());

        // filtro por profissional mantém bloqueios gerais e os da própria profissional
        mvc.perform(get("/api/admin/agenda").param("inicio", "2026-07-06").param("fim", "2026-07-06")
                        .param("profissional", ana.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profissionais", hasSize(1)))
                .andExpect(jsonPath("$.agendamentos", hasSize(1)))
                .andExpect(jsonPath("$.bloqueios", hasSize(1)))
                .andExpect(jsonPath("$.bloqueios[0].profissionalId").value(nullValue()));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void apiValidaIntervalo() throws Exception {
        mvc.perform(get("/api/admin/agenda")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/agenda").param("inicio", "2026-07-10").param("fim", "2026-07-09"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/admin/agenda").param("inicio", "2026-07-01").param("fim", "2026-09-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void acoesVoltamParaAgendaEListaPreenchimentoRapido() throws Exception {
        Servico servico = servicoRepository.save(new Servico("Gel", null, 60, new BigDecimal("90.00"), true));
        Profissional ana = profissionalRepository.save(
                new Profissional("Ana", "ana.acao@ex.com", true, Set.of(servico.getId())));
        Cliente cliente = clienteRepository.save(new Cliente("Carla", "carla.acao@ex.com", "(11) 98888-1234"));
        Agendamento ag = agendamentoRepository.save(
                new Agendamento(cliente, ana, servico, LocalDateTime.now().plusDays(3).withHour(10).withMinute(0)));

        mvc.perform(post("/admin/agendamentos/{id}/concluir", ag.getId()).param("origem", "agenda").with(csrf()))
                .andExpect(redirectedUrl("/admin/agenda"));
        mvc.perform(post("/admin/agendamentos/{id}/remarcar", ag.getId()).param("origem", "agenda").with(csrf()))
                .andExpect(redirectedUrl("/admin/agenda"));
        mvc.perform(post("/admin/agendamentos/{id}/remarcar", ag.getId()).with(csrf()))
                .andExpect(redirectedUrl("/admin/agendamentos"));

        mvc.perform(get("/admin/agendamentos")
                        .param("novoInicio", "2026-07-06T09:30")
                        .param("novoProfissionalId", ana.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("agendamentoForm",
                        org.hamcrest.Matchers.hasProperty("inicio", org.hamcrest.Matchers.is(DIA.atTime(9, 30)))))
                .andExpect(content().string(containsString("2026-07-06T09:30")));
    }
}

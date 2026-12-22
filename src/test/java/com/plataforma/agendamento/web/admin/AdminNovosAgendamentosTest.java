package com.plataforma.agendamento.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Testes MVC para o contador/badge de novos agendamentos no painel e a lista "novos desde a última visita".
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminNovosAgendamentosTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private ProfissionalRepository profissionalRepository;

    @Autowired
    private ServicoRepository servicoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    private Servico servico;
    private Profissional profissional;

    @BeforeEach
    void preparar() {
        limpar();
        servico = servicoRepository.save(new Servico("Manicure", null, 45, new BigDecimal("60.00"), true));
        profissional = profissionalRepository.save(new Profissional("Ana", "ana.novos@ex.com", true,
                Set.of(servico.getId())));
    }

    @AfterEach
    void limpar() {
        agendamentoRepository.deleteAll();
        profissionalRepository.deleteAll();
        servicoRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void exibeBadgeEListaNovosDesdeUltimaVisitaEAtualizaCookie() throws Exception {
        // Sem agendamentos: sem badge, sem seção de novos
        mvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("novosAgendamentosCount", 0L))
                .andExpect(content().string(not(containsString("Novos desde a última visita"))))
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        containsString(AdminCookieVisita.NOME_COOKIE + "=0")));

        // Cria dois agendamentos
        Cliente c1 = clienteRepository.save(new Cliente("Camila Primeira", null, "+5511999990001"));
        Cliente c2 = clienteRepository.save(new Cliente("Daniela Segunda", null, "+5511999990002"));
        Agendamento a1 = agendamentoRepository.save(
                new Agendamento(c1, profissional, servico, LocalDateTime.of(2027, 1, 10, 9, 0)));
        Agendamento a2 = agendamentoRepository.save(
                new Agendamento(c2, profissional, servico, LocalDateTime.of(2027, 1, 10, 10, 0)));

        // Em outra tela do painel (ex.: /admin/servicos) com cookie antigo = 0, o badge mostra 2
        mvc.perform(get("/admin/servicos")
                        .cookie(new Cookie(AdminCookieVisita.NOME_COOKIE, "0")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("novosAgendamentosCount", 2L))
                .andExpect(content().string(containsString("admin-nav-badge")))
                .andExpect(content().string(containsString("2 novos agendamentos")));

        // Ao visitar o dashboard com cookie = 0, exibe os 2 novos e grava Set-Cookie com a2.id
        MvcResult visitaDashboard = mvc.perform(get("/admin")
                        .cookie(new Cookie(AdminCookieVisita.NOME_COOKIE, "0")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("novosAgendamentosCount", 2L))
                .andExpect(content().string(containsString("Novos desde a última visita")))
                .andExpect(content().string(containsString("Camila Primeira")))
                .andExpect(content().string(containsString("Daniela Segunda")))
                .andReturn();

        String setCookie = visitaDashboard.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie)
                .contains(AdminCookieVisita.NOME_COOKIE + "=" + a2.getId())
                .contains("HttpOnly")
                .contains("SameSite=Lax")
                .contains("Path=/admin");

        // Próxima visita com cookie = a2.id: nenhum novo agendamento
        mvc.perform(get("/admin")
                        .cookie(new Cookie(AdminCookieVisita.NOME_COOKIE, String.valueOf(a2.getId()))))
                .andExpect(status().isOk())
                .andExpect(model().attribute("novosAgendamentosCount", 0L))
                .andExpect(content().string(not(containsString("Novos desde a última visita"))));

        // Chega um 3º agendamento: mostra apenas ele (contador = 1)
        Cliente c3 = clienteRepository.save(new Cliente("Elisa Terceira", null, "+5511999990003"));
        Agendamento a3 = agendamentoRepository.save(
                new Agendamento(c3, profissional, servico, LocalDateTime.of(2027, 1, 11, 11, 0)));

        mvc.perform(get("/admin")
                        .cookie(new Cookie(AdminCookieVisita.NOME_COOKIE, String.valueOf(a2.getId()))))
                .andExpect(status().isOk())
                .andExpect(model().attribute("novosAgendamentosCount", 1L))
                .andExpect(content().string(containsString("Elisa Terceira")))
                .andExpect(content().string(not(containsString("Camila Primeira"))))
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        containsString(AdminCookieVisita.NOME_COOKIE + "=" + a3.getId())));

        // Ação explícita "Marcar como vistos"
        mvc.perform(post("/admin/novos/marcar-vistos").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andExpect(flash().attributeExists("sucesso"))
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        containsString(AdminCookieVisita.NOME_COOKIE + "=" + a3.getId())));

        // Cookie inválido ou obsoleto (maior que maxId) é normalizado sem erro
        mvc.perform(get("/admin/servicos")
                        .cookie(new Cookie(AdminCookieVisita.NOME_COOKIE, "invalido")))
                .andExpect(status().isOk())
                .andExpect(model().attribute("novosAgendamentosCount", 3L));

        mvc.perform(get("/admin/servicos")
                        .cookie(new Cookie(AdminCookieVisita.NOME_COOKIE, String.valueOf(a3.getId() + 999))))
                .andExpect(status().isOk())
                .andExpect(model().attribute("novosAgendamentosCount", 3L));

        assertThat(a1.getId()).isLessThan(a2.getId());
    }

    @Test
    void loginNaoExpoeContadorDeNovosAgendamentos() throws Exception {
        Cliente c = clienteRepository.save(new Cliente("Publica", null, "+5511999990009"));
        agendamentoRepository.save(
                new Agendamento(c, profissional, servico, LocalDateTime.of(2027, 1, 10, 9, 0)));

        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("novosAgendamentosCount", 0L));
    }
}

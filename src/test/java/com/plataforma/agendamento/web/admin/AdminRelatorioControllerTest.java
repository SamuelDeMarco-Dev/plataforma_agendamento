package com.plataforma.agendamento.web.admin;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Testes MVC da página {@code /admin/relatorios} e da exportação CSV em {@code /admin/relatorios/exportar.csv}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminRelatorioControllerTest {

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

    @BeforeEach
    @AfterEach
    void limpar() {
        agendamentoRepository.deleteAll();
        profissionalRepository.deleteAll();
        servicoRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    @Test
    void protegeRotasDeRelatoriosECsvParaAdmin() throws Exception {
        mvc.perform(get("/admin/relatorios"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mvc.perform(get("/admin/relatorios/exportar.csv"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mvc.perform(get("/admin/relatorios").with(oauth2Login()
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/acesso-negado"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void renderizaRelatoriosComFiltrosDePeriodoEExportaCsv() throws Exception {
        Servico servico = servicoRepository.save(
                new Servico("Alongamento Gel", null, 60, new BigDecimal("150.00"), true));
        Profissional prof = profissionalRepository.save(
                new Profissional("Fernanda", "fer.rel@ex.com", true, Set.of(servico.getId())));
        Cliente cliente = clienteRepository.save(
                new Cliente("Renata Fiel", "renata@ex.com", "(11) 98888-1234"));

        Agendamento a1 = agendamentoRepository.save(
                new Agendamento(cliente, prof, servico, LocalDateTime.of(2026, 7, 5, 10, 0)));
        a1.concluir();
        agendamentoRepository.save(a1);

        agendamentoRepository.save(
                new Agendamento(cliente, prof, servico, LocalDateTime.of(2026, 7, 12, 14, 0)));

        Agendamento a3 = agendamentoRepository.save(
                new Agendamento(cliente, prof, servico, LocalDateTime.of(2026, 7, 15, 16, 0)));
        a3.marcarNaoCompareceu();
        agendamentoRepository.save(a3);

        // Sem parâmetros (mês atual)
        mvc.perform(get("/admin/relatorios"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/relatorios"))
                .andExpect(model().attribute("abaAtiva", "relatorios"));

        // Apenas dataInicio ou apenas dataFim
        mvc.perform(get("/admin/relatorios").param("dataInicio", "2026-07-01"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("filtroDataInicio", LocalDate.of(2026, 7, 1)));

        mvc.perform(get("/admin/relatorios").param("dataFim", "2026-07-31"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("filtroDataInicio", LocalDate.of(2026, 7, 1)))
                .andExpect(model().attribute("filtroDataFim", LocalDate.of(2026, 7, 31)));

        // Período completo com dados
        mvc.perform(get("/admin/relatorios")
                        .param("dataInicio", "2026-07-01")
                        .param("dataFim", "2026-07-31")
                        .param("profissionalId", prof.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/relatorios"))
                .andExpect(content().string(containsString("Relatórios")))
                .andExpect(content().string(containsString("150,00")))
                .andExpect(content().string(containsString("300,00")))
                .andExpect(content().string(containsString("Alongamento Gel")))
                .andExpect(content().string(containsString("Renata Fiel")))
                .andExpect(content().string(containsString("33,3%")))
                .andExpect(content().string(containsString("/admin/relatorios/exportar.csv")));

        // Período invertido mostra erro amigável e volta ao mês atual
        mvc.perform(get("/admin/relatorios")
                        .param("dataInicio", "2026-07-31")
                        .param("dataFim", "2026-07-01"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroFiltro"));

        // Exportação CSV válida
        mvc.perform(get("/admin/relatorios/exportar.csv")
                        .param("dataInicio", "2026-07-01")
                        .param("dataFim", "2026-07-31")
                        .param("profissionalId", prof.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("relatorio-agendamentos-2026-07-01-a-2026-07-31.csv")))
                .andExpect(content().string(containsString("RESUMO DO PERIODO")))
                .andExpect(content().string(containsString("Alongamento Gel")))
                .andExpect(content().string(containsString("Renata Fiel")))
                .andExpect(content().string(containsString("Faturamento realizado (R$),150.00")));

        // Exportação CSV com período invertido retorna 400
        mvc.perform(get("/admin/relatorios/exportar.csv")
                        .param("dataInicio", "2026-07-31")
                        .param("dataFim", "2026-07-01"))
                .andExpect(status().isBadRequest());
    }
}

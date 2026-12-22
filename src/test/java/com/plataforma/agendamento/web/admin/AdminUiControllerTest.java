package com.plataforma.agendamento.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.application.ServicoService;
import com.plataforma.agendamento.application.agendamento.AgendamentoService;
import com.plataforma.agendamento.application.bloqueio.BloqueioAgendaService;
import com.plataforma.agendamento.application.cliente.ClienteService;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.HorarioAtendimentoRepository;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.bloqueio.BloqueioAgendaRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import com.plataforma.agendamento.web.dto.HorarioRequest;
import com.plataforma.agendamento.web.dto.HorarioResponse;
import com.plataforma.agendamento.web.dto.ProfissionalRequest;
import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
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
 * Testes de integração MVC das telas administrativas em Thymeleaf: segurança, dashboard em widgets,
 * CRUD de serviços, profissionais/horários, bloqueios e gestão de agendamentos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminUiControllerTest {

    private static final DateTimeFormatter ISO_LOCAL_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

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

    @Autowired
    private ServicoService servicoService;

    @Autowired
    private ProfissionalService profissionalService;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private BloqueioAgendaService bloqueioService;

    @Autowired
    private AgendamentoService agendamentoService;

    @BeforeEach
    @AfterEach
    void limparBanco() {
        agendamentoRepository.deleteAll();
        bloqueioRepository.deleteAll();
        horarioRepository.deleteAll();
        profissionalRepository.deleteAll();
        servicoRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    @Test
    void segurancaLoginEAcessoNegado() throws Exception {
        mvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/login"))
                .andExpect(content().string(containsString("/oauth2/authorization/google")))
                .andExpect(content().string(containsString("Acesso restrito a contas autorizadas de administrador.")))
                .andExpect(content().string(not(containsString("ADMIN_EMAILS"))))
                .andExpect(content().string(not(containsString("GOOGLE_CLIENT_ID"))))
                .andExpect(content().string(not(containsString("GOOGLE_CLIENT_SECRET"))));

        mvc.perform(get("/css/tokens.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("--cor-destaque")));

        mvc.perform(get("/css/base.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(".ds-card")));

        mvc.perform(get("/css/admin.css"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("admin-shell")))
                .andExpect(content().string(not(containsString("--apple-blue"))));

        mvc.perform(get("/admin").with(oauth2Login()
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/acesso-negado"));

        mvc.perform(get("/acesso-negado"))
                .andExpect(status().isForbidden())
                .andExpect(view().name("admin/acesso-negado"))
                .andExpect(content().string(containsString("Permissão necessária")));

        mvc.perform(get("/login").with(oauth2Login()
                        .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    void dashboardExibeWidgetsComDadosDoDiaProximosEBloqueios() throws Exception {
        Servico servico = servicoService.criar("Manicure Gel", "Esmaltação em gel", 45,
                new BigDecimal("85.00"), true);
        ProfissionalResponse prof = profissionalService.criar(new ProfissionalRequest(
                "Ana Paula", "ana@studio.com", true, Set.of(servico.getId())));
        LocalDate amanha = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(1);
        profissionalService.adicionarHorario(prof.id(), new HorarioRequest(
                amanha.getDayOfWeek(), LocalTime.of(8, 0), LocalTime.of(19, 0)));
        Cliente cliente = clienteService.criar("Beatriz Costa", "bia@email.com", "(11) 98888-1111");
        agendamentoService.criar(cliente.getId(), prof.id(), servico.getId(),
                amanha.atTime(10, 0));
        bloqueioService.criar(null, amanha.plusDays(2).atTime(0, 0), amanha.plusDays(2).atTime(23, 59),
                "Feriado municipal");

        mvc.perform(get("/admin").with(oauth2Login()
                        .attributes(attrs -> attrs.put("name", "Samuel Admin"))
                        .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"))
                .andExpect(model().attributeExists("resumo", "agendamentosHoje", "proximosAgendamentos",
                        "bloqueiosAtivos"))
                .andExpect(content().string(containsString("Visão Geral")))
                .andExpect(content().string(containsString("/css/tokens.css")))
                .andExpect(content().string(containsString("/css/base.css")))
                .andExpect(content().string(containsString("ds-pagina")))
                .andExpect(content().string(containsString("admin-sidebar")))
                .andExpect(content().string(containsString("aria-current=\"page\"")))
                .andExpect(content().string(containsString("Pular para o conteúdo")))
                .andExpect(content().string(containsString("Beatriz Costa")))
                .andExpect(content().string(containsString("Feriado municipal")));
    }

    @Test
    void dashboardMostraChecklistQuandoFaltaConfiguracao() throws Exception {
        Servico servico = servicoService.criar("Combo", "pé e mão", 60, new BigDecimal("50.00"), true);
        profissionalService.criar(new ProfissionalRequest("Ana", "ana.chk@studio.com", true,
                Set.of(servico.getId())));

        mvc.perform(get("/admin").with(oauth2Login().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(model().attribute("checklistHorarios", false))
                .andExpect(model().attribute("checklistVinculo", true))
                .andExpect(content().string(containsString("Configuração inicial")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void crudServicosCompletoETratamentoDeErros() throws Exception {
        mvc.perform(get("/admin/servicos"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/servicos"));

        mvc.perform(post("/admin/servicos").with(csrf())
                        .param("nome", "Pedicure Spa")
                        .param("descricao", "Hidratação completa")
                        .param("duracaoMinutos", "60")
                        .param("preco", "95.00")
                        .param("ativo", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/servicos"))
                .andExpect(flash().attributeExists("sucesso"));

        Servico criado = servicoService.listar().get(0);
        assertThat(criado.getNome()).isEqualTo("Pedicure Spa");

        mvc.perform(post("/admin/servicos").with(csrf())
                        .param("nome", "")
                        .param("duracaoMinutos", "0")
                        .param("preco", "-5"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/servicos"))
                .andExpect(model().attributeHasFieldErrors("form", "nome", "duracaoMinutos", "preco"));

        mvc.perform(get("/admin/servicos").param("editar", criado.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editandoId", criado.getId()))
                .andExpect(content().string(containsString("Pedicure Spa")));

        mvc.perform(get("/admin/servicos").param("editar", "99999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        mvc.perform(post("/admin/servicos/{id}", criado.getId()).with(csrf())
                        .param("nome", "Pedicure Luxo")
                        .param("descricao", " ")
                        .param("duracaoMinutos", "50")
                        .param("preco", "110.00")
                        .param("ativo", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(servicoService.buscar(criado.getId()).getNome()).isEqualTo("Pedicure Luxo");

        mvc.perform(post("/admin/servicos/{id}", criado.getId()).with(csrf())
                        .param("nome", "")
                        .param("duracaoMinutos", "50")
                        .param("preco", "110.00"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editandoId", criado.getId()));

        mvc.perform(post("/admin/servicos/{id}", 99999L).with(csrf())
                        .param("nome", "Inexistente")
                        .param("duracaoMinutos", "30")
                        .param("preco", "50.00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        mvc.perform(post("/admin/servicos/{id}/remover", criado.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(servicoService.listar()).isEmpty();

        mvc.perform(post("/admin/servicos/{id}/remover", 99999L).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void crudProfissionaisEHorariosCompleto() throws Exception {
        Servico servico = servicoService.criar("Manicure", null, 45, new BigDecimal("55.00"), true);

        mvc.perform(get("/admin/profissionais"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/profissionais"));

        mvc.perform(post("/admin/profissionais").with(csrf())
                        .param("nome", "Carla Mendes")
                        .param("email", "carla@studio.com")
                        .param("ativo", "true")
                        .param("servicoIds", servico.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/profissionais"))
                .andExpect(flash().attributeExists("sucesso"));

        ProfissionalResponse prof = profissionalService.listar().get(0);

        // E-mail duplicado
        mvc.perform(post("/admin/profissionais").with(csrf())
                        .param("nome", "Outra Carla")
                        .param("email", "carla@studio.com")
                        .param("ativo", "true"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroFormulario"));

        // Validação inválida
        mvc.perform(post("/admin/profissionais").with(csrf())
                        .param("nome", "")
                        .param("email", "invalido"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "nome", "email"));

        // Edição
        mvc.perform(get("/admin/profissionais").param("editar", prof.id().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editandoId", prof.id()));

        mvc.perform(get("/admin/profissionais").param("editar", "99999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        mvc.perform(post("/admin/profissionais/{id}", prof.id()).with(csrf())
                        .param("nome", "Carla M. Silva")
                        .param("email", "carla@studio.com")
                        .param("ativo", "true")
                        .param("servicoIds", servico.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));

        mvc.perform(post("/admin/profissionais/{id}", prof.id()).with(csrf())
                        .param("nome", "")
                        .param("email", "carla@studio.com"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editandoId", prof.id()));

        mvc.perform(post("/admin/profissionais/{id}", 99999L).with(csrf())
                        .param("nome", "Nao Existe")
                        .param("email", "nao@studio.com"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroFormulario"));

        // Horários
        mvc.perform(get("/admin/profissionais/{id}/horarios", prof.id()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/profissional-horarios"));

        mvc.perform(get("/admin/profissionais/{id}/horarios", 99999L))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        mvc.perform(post("/admin/profissionais/{id}/horarios", prof.id()).with(csrf())
                        .param("diaSemana", DayOfWeek.MONDAY.name())
                        .param("inicio", "09:00")
                        .param("fim", "12:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/profissionais/" + prof.id() + "/horarios"))
                .andExpect(flash().attributeExists("sucesso"));

        // Vários dias de uma vez (ter-qui)
        mvc.perform(post("/admin/profissionais/{id}/horarios", prof.id()).with(csrf())
                        .param("dias", "TUESDAY", "WEDNESDAY", "THURSDAY")
                        .param("inicio", "08:00")
                        .param("fim", "18:00"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        org.assertj.core.api.Assertions.assertThat(profissionalService.listarHorarios(prof.id())).hasSize(4);
        mvc.perform(get("/admin/profissionais/{id}/horarios", prof.id()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"dias\"")));

        // Sobreposição
        mvc.perform(post("/admin/profissionais/{id}/horarios", prof.id()).with(csrf())
                        .param("diaSemana", DayOfWeek.MONDAY.name())
                        .param("inicio", "11:00")
                        .param("fim", "14:00"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroFormulario"));

        // Validação vazia de horário
        mvc.perform(post("/admin/profissionais/{id}/horarios", prof.id()).with(csrf())
                        .param("dias", DayOfWeek.FRIDAY.name()))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("horarioForm", "inicio", "fim"));

        HorarioResponse horario = profissionalService.listarHorarios(prof.id()).get(0);
        mvc.perform(post("/admin/profissionais/{id}/horarios/{hid}/remover", prof.id(), horario.id()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));

        mvc.perform(post("/admin/profissionais/{id}/horarios/{hid}/remover", prof.id(), 99999L).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        // Remoção do profissional
        mvc.perform(post("/admin/profissionais/{id}/remover", prof.id()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));

        mvc.perform(post("/admin/profissionais/{id}/remover", 99999L).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void crudBloqueiosCompleto() throws Exception {
        ProfissionalResponse prof = profissionalService.criar(new ProfissionalRequest(
                "Julia Lima", "julia@studio.com", true, Set.of()));
        LocalDateTime inicio = LocalDateTime.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(3)
                .withHour(9).withMinute(0).withSecond(0).withNano(0);
        LocalDateTime fim = inicio.plusHours(4);

        mvc.perform(get("/admin/bloqueios"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/bloqueios"));

        mvc.perform(post("/admin/bloqueios").with(csrf())
                        .param("profissionalId", prof.id().toString())
                        .param("inicio", inicio.format(ISO_LOCAL_MIN))
                        .param("fim", fim.format(ISO_LOCAL_MIN))
                        .param("motivo", "Consulta médica"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/bloqueios"))
                .andExpect(flash().attributeExists("sucesso"));

        BloqueioAgenda criado = bloqueioService.listar().get(0);
        assertThat(criado.getMotivo()).isEqualTo("Consulta médica");

        // Intervalo inválido
        mvc.perform(post("/admin/bloqueios").with(csrf())
                        .param("inicio", fim.format(ISO_LOCAL_MIN))
                        .param("fim", inicio.format(ISO_LOCAL_MIN))
                        .param("motivo", "Invertido"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroFormulario"));

        // Validação vazia
        mvc.perform(post("/admin/bloqueios").with(csrf())
                        .param("motivo", ""))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "inicio", "fim", "motivo"));

        // Edição
        mvc.perform(get("/admin/bloqueios").param("editar", criado.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editandoId", criado.getId()));

        mvc.perform(get("/admin/bloqueios").param("editar", "99999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        // Atualizar para bloqueio geral
        mvc.perform(post("/admin/bloqueios/{id}", criado.getId()).with(csrf())
                        .param("profissionalId", "")
                        .param("inicio", inicio.format(ISO_LOCAL_MIN))
                        .param("fim", fim.plusHours(2).format(ISO_LOCAL_MIN))
                        .param("motivo", "Feriado geral"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(bloqueioService.buscar(criado.getId()).isGeral()).isTrue();

        mvc.perform(post("/admin/bloqueios/{id}", criado.getId()).with(csrf())
                        .param("inicio", fim.format(ISO_LOCAL_MIN))
                        .param("fim", inicio.format(ISO_LOCAL_MIN))
                        .param("motivo", "Invalido"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroFormulario"));

        mvc.perform(post("/admin/bloqueios/{id}", criado.getId()).with(csrf())
                        .param("motivo", ""))
                .andExpect(status().isOk())
                .andExpect(model().attribute("editandoId", criado.getId()));

        mvc.perform(post("/admin/bloqueios/{id}", 99999L).with(csrf())
                        .param("inicio", inicio.format(ISO_LOCAL_MIN))
                        .param("fim", fim.format(ISO_LOCAL_MIN))
                        .param("motivo", "Nao existe"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        // Remoção
        mvc.perform(post("/admin/bloqueios/{id}/remover", criado.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));

        mvc.perform(post("/admin/bloqueios/{id}/remover", 99999L).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void gestaoDeAgendamentosFiltrosCriacaoRemarcacaoETransicoes() throws Exception {
        Servico servico = servicoService.criar("Alongamento", "Fibra de vidro", 60,
                new BigDecimal("180.00"), true);
        ProfissionalResponse prof = profissionalService.criar(new ProfissionalRequest(
                "Fernanda Rocha", "fer@studio.com", true, Set.of(servico.getId())));
        LocalDate dia = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(2);
        profissionalService.adicionarHorario(prof.id(), new HorarioRequest(
                dia.getDayOfWeek(), LocalTime.of(8, 0), LocalTime.of(19, 0)));

        // Cadastro rápido de cliente
        mvc.perform(post("/admin/agendamentos/clientes").with(csrf())
                        .param("nome", "Larissa Alves")
                        .param("email", "larissa@email.com")
                        .param("telefone", "(11) 97777-2222"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));

        // E-mail duplicado e validação
        mvc.perform(post("/admin/agendamentos/clientes").with(csrf())
                        .param("nome", "Larissa 2")
                        .param("email", "larissa@email.com")
                        .param("telefone", "11999999999"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        mvc.perform(post("/admin/agendamentos/clientes").with(csrf())
                        .param("nome", "")
                        .param("email", "x")
                        .param("telefone", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        Cliente cliente = clienteService.listar().get(0);

        // Criar agendamento via MVC
        LocalDateTime horario1 = dia.atTime(10, 0);
        mvc.perform(post("/admin/agendamentos").with(csrf())
                        .param("clienteId", cliente.getId().toString())
                        .param("profissionalId", prof.id().toString())
                        .param("servicoId", servico.getId().toString())
                        .param("inicio", horario1.format(ISO_LOCAL_MIN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/agendamentos"))
                .andExpect(flash().attributeExists("sucesso"));

        // Conflito no mesmo horário e formulário inválido
        mvc.perform(post("/admin/agendamentos").with(csrf())
                        .param("clienteId", cliente.getId().toString())
                        .param("profissionalId", prof.id().toString())
                        .param("servicoId", servico.getId().toString())
                        .param("inicio", horario1.format(ISO_LOCAL_MIN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        mvc.perform(post("/admin/agendamentos").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        Agendamento ag1 = agendamentoRepository.findAll().get(0);

        // Listagem com filtros válidos e filtro inválido (data + dataInicio)
        mvc.perform(get("/admin/agendamentos")
                        .param("data", dia.toString())
                        .param("profissionalId", prof.id().toString())
                        .param("status", StatusAgendamento.AGENDADO.name()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/agendamentos"))
                .andExpect(content().string(containsString("Larissa Alves")));

        mvc.perform(get("/admin/agendamentos")
                        .param("data", dia.toString())
                        .param("dataInicio", dia.toString()))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("erroFiltro"));

        // Remarcar
        mvc.perform(post("/admin/agendamentos/{id}/remarcar", ag1.getId()).with(csrf())
                        .param("novoInicio", dia.atTime(11, 0).format(ISO_LOCAL_MIN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));

        mvc.perform(post("/admin/agendamentos/{id}/remarcar", ag1.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        // Concluir a partir do dashboard e repetir transição inválida
        mvc.perform(post("/admin/agendamentos/{id}/concluir", ag1.getId()).with(csrf())
                        .param("origem", "dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(agendamentoService.buscar(ag1.getId()).getStatus()).isEqualTo(StatusAgendamento.CONCLUIDO);

        mvc.perform(post("/admin/agendamentos/{id}/concluir", ag1.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/agendamentos"))
                .andExpect(flash().attributeExists("erro"));

        mvc.perform(post("/admin/agendamentos/{id}/remarcar", ag1.getId()).with(csrf())
                        .param("novoInicio", dia.atTime(14, 0).format(ISO_LOCAL_MIN)))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        // Não compareceu e Cancelar em outros dois agendamentos
        Agendamento ag2 = agendamentoService.criar(cliente.getId(), prof.id(), servico.getId(), dia.atTime(13, 0));
        mvc.perform(post("/admin/agendamentos/{id}/nao-compareceu", ag2.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(agendamentoService.buscar(ag2.getId()).getStatus()).isEqualTo(StatusAgendamento.NAO_COMPARECEU);

        mvc.perform(post("/admin/agendamentos/{id}/nao-compareceu", ag2.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        Agendamento ag3 = agendamentoService.criar(cliente.getId(), prof.id(), servico.getId(), dia.atTime(15, 0));
        mvc.perform(post("/admin/agendamentos/{id}/cancelar", ag3.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(agendamentoService.buscar(ag3.getId()).getStatus()).isEqualTo(StatusAgendamento.CANCELADO);

        mvc.perform(post("/admin/agendamentos/{id}/cancelar", ag3.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        // Tentativa de remover serviço/profissional vinculado a agendamento mostra erro amigável
        mvc.perform(post("/admin/servicos/{id}/remover", servico.getId()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));

        mvc.perform(post("/admin/profissionais/{id}/remover", prof.id()).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("erro"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void pendenciasUxPluralizacaoDatasPtBrValidacaoELogin() throws Exception {
        Servico servico = servicoService.criar("Manicure", null, 45, new BigDecimal("60.00"), true);
        ProfissionalResponse prof = profissionalService.criar(new ProfissionalRequest(
                "Ana Paula", "ana.ux@studio.com", true, Set.of(servico.getId())));
        LocalDate dia = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo")).plusDays(2);
        profissionalService.adicionarHorario(prof.id(), new HorarioRequest(
                dia.getDayOfWeek(), LocalTime.of(9, 0), LocalTime.of(18, 0)));
        Cliente cliente = clienteService.criar("Maria UX", "maria.ux@email.com", "(11) 98888-0000");
        agendamentoService.criar(cliente.getId(), prof.id(), servico.getId(), dia.atTime(10, 0));
        bloqueioService.criar(null, dia.plusDays(1).atTime(8, 0), dia.plusDays(1).atTime(12, 0), "Treinamento");

        DateTimeFormatter dataBr = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        // Pluralização correta para 1 registro em cada tela admin e /agendar
        mvc.perform(get("/admin/servicos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1 item")))
                .andExpect(content().string(not(containsString("1 itens"))));

        mvc.perform(get("/admin/profissionais"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1 profissional")))
                .andExpect(content().string(not(containsString("1 profissionais"))))
                .andExpect(content().string(containsString("1 faixa · Horários de atendimento")));

        mvc.perform(get("/admin/profissionais/{id}/horarios", prof.id()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1 faixa")))
                .andExpect(content().string(not(containsString("1 faixas"))))
                .andExpect(content().string(containsString("09:00 às 18:00")));

        mvc.perform(get("/admin/bloqueios"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1 bloqueio")))
                .andExpect(content().string(not(containsString("1 bloqueios"))))
                .andExpect(content().string(containsString(dia.plusDays(1).format(dataBr) + " 08:00")));

        mvc.perform(get("/admin/agendamentos").param("data", dia.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1 encontrado")))
                .andExpect(content().string(not(containsString("1 encontrados"))))
                .andExpect(content().string(containsString("Dia: " + dia.format(dataBr))))
                .andExpect(content().string(containsString("10:00 – 10:45")));

        mvc.perform(get("/admin/agendamentos")
                        .param("dataInicio", dia.toString())
                        .param("dataFim", dia.plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "Período: " + dia.format(dataBr) + " a " + dia.plusDays(1).format(dataBr))));

        mvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1 bloqueio")))
                .andExpect(content().string(not(containsString("1 bloqueios"))));

        mvc.perform(get("/agendar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("1 disponível")))
                .andExpect(content().string(not(containsString("1 disponíveis"))));

        // Plural para 2 itens
        servicoService.criar("Pedicure", null, 45, new BigDecimal("70.00"), true);
        mvc.perform(get("/admin/servicos"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2 itens")));

        // Erro de validação renderiza resumo no topo e marca campo com aria-invalid e is-invalid
        mvc.perform(post("/admin/servicos").with(csrf())
                        .param("nome", "")
                        .param("duracaoMinutos", "0")
                        .param("preco", "-5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Corrija os campos destacados abaixo antes de continuar.")))
                .andExpect(content().string(containsString("aria-invalid=\"true\"")))
                .andExpect(content().string(containsString("is-invalid")));
    }
}

package com.plataforma.agendamento.web.publico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.plataforma.agendamento.application.cliente.ClienteContaService;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

/** Vínculo seguro: o WhatsApp digitado nunca dá acesso a agendamentos alheios; só e-mail igual ou token. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class VinculoSeguroTest {

    private static final String WHATSAPP_VITIMA = "+5511999990000";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ClienteContaService contaService;

    @Autowired
    private ClienteRepository clientes;

    @Autowired
    private AgendamentoRepository agendamentos;

    @Autowired
    private ProfissionalRepository profissionais;

    @Autowired
    private ServicoRepository servicos;

    private Agendamento agendamentoDaVitima;

    private static RequestPostProcessor logado(String sub, String email) {
        return oidcLogin().idToken(t -> t.subject(sub).claim("email", email).claim("name", "Pessoa " + sub))
                .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"));
    }

    @BeforeEach
    void dados() {
        Servico servico = servicos.save(new Servico("Corte seguro", null, 60, new BigDecimal("50.00"), true));
        Profissional profissional = profissionais.save(
                new Profissional("Ana segura", "ana.segura@ex.com", true, Set.of(servico.getId())));
        Cliente vitima = clientes.save(new Cliente("Maria Vítima", null, WHATSAPP_VITIMA));
        agendamentoDaVitima = agendamentos.save(new Agendamento(vitima, profissional, servico,
                LocalDateTime.parse("2099-01-05T09:00:00")));
    }

    @Test
    void whatsappDeTerceiroNaoExibeNemPermiteAcoesSobreAgendamentoAlheio() throws Exception {
        // Atacante informa o WhatsApp da vítima no perfil da própria conta.
        mvc.perform(post("/meus-agendamentos/perfil").with(logado("atacante", "atq@ex.com")).with(csrf())
                        .param("nome", "Atacante").param("whatsapp", "(11) 99999-0000"))
                .andExpect(redirectedUrl("/meus-agendamentos"));

        String token = agendamentoDaVitima.getTokenPublico();
        mvc.perform(get("/meus-agendamentos").with(logado("atacante", "atq@ex.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(token))))
                .andExpect(content().string(not(containsString("Maria Vítima"))));
        assertThat(agendamentos.findByClienteIdOrderByInicioDesc(
                clientes.findByGoogleSubject("atacante").orElseThrow().getId())).isEmpty();
        assertThat(agendamentoDaVitima.getCliente().getGoogleSubject()).isNull();
        assertThat(agendamentoDaVitima.getCliente().getNome()).isEqualTo("Maria Vítima");
    }

    @Test
    void agendarLogadoComWhatsappDeTerceiroNaoUsaNemExpoeOCadastroAlheio() throws Exception {
        contaService.garantirConta("atacante", "atq@ex.com", "Atacante", "+5521977776666");

        mvc.perform(get("/agendar").with(logado("atacante", "atq@ex.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-cliente-nome=\"Atacante\"")))
                .andExpect(content().string(not(containsString("Maria Vítima"))))
                .andExpect(content().string(not(containsString(WHATSAPP_VITIMA))));
    }

    @Test
    void vinculoPorEmailVerificadoIgualFunciona() throws Exception {
        Cliente comEmail = clientes.save(new Cliente("Joana", "joana@ex.com", "+5521977776666"));
        agendamentos.save(new Agendamento(comEmail, agendamentoDaVitima.getProfissional(),
                agendamentoDaVitima.getServico(), LocalDateTime.parse("2099-01-05T11:00:00")));

        mvc.perform(get("/meus-agendamentos").with(logado("joana-sub", "Joana@Ex.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Joana")));

        assertThat(clientes.findByGoogleSubject("joana-sub").orElseThrow().getId()).isEqualTo(comEmail.getId());
    }

    @Test
    void vinculoPorTokenAdicionaAgendamentoELiberaAcoesNaConta() throws Exception {
        String token = agendamentoDaVitima.getTokenPublico();
        contaService.garantirConta("maria-sub", "maria@ex.com", "Maria", "+5521977776666");

        mvc.perform(get("/agendamento/" + token).with(logado("maria-sub", "maria@ex.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Adicionar à minha conta")));
        mvc.perform(post("/agendamento/" + token + "/vincular").with(logado("maria-sub", "maria@ex.com"))
                        .with(csrf()).param("todos", "true"))
                .andExpect(redirectedUrl("/agendamento/" + token));

        Cliente conta = clientes.findByGoogleSubject("maria-sub").orElseThrow();
        assertThat(agendamentos.findByClienteIdOrderByInicioDesc(conta.getId())).hasSize(1);
        mvc.perform(get("/meus-agendamentos").with(logado("maria-sub", "maria@ex.com")))
                .andExpect(content().string(containsString(token)));
    }

    @Test
    void vincularPorTokenExigeLoginECsrfENaoMoveAgendamentoDeOutraConta() throws Exception {
        String token = agendamentoDaVitima.getTokenPublico();
        mvc.perform(post("/agendamento/" + token + "/vincular").with(csrf()))
                .andExpect(redirectedUrl("/agendamento/" + token));
        mvc.perform(post("/agendamento/" + token + "/vincular").with(logado("x", "x@ex.com")))
                .andExpect(status().isForbidden());
        assertThat(agendamentoDaVitima.getCliente().getNome()).isEqualTo("Maria Vítima");

        agendamentoDaVitima.getCliente().vincularGoogle("dona");
        contaService.garantirConta("x", "x@ex.com", "X", "+5521977776666");
        mvc.perform(post("/agendamento/" + token + "/vincular").with(logado("x", "x@ex.com")).with(csrf()))
                .andExpect(redirectedUrl("/agendamento/" + token));
        assertThat(agendamentoDaVitima.getCliente().getGoogleSubject()).isEqualTo("dona");
    }
}

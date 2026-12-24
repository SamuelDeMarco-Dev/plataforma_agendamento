package com.plataforma.agendamento.web.publico;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Testes de integração de {@code POST /api/publico/agendamentos}. 2099-01-05 é uma segunda-feira.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AgendamentoPublicoControllerTest {

    private static final String URL = "/api/publico/agendamentos";
    private static final String DIA = "2099-01-05";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository agendamentoRepository;

    @Autowired
    private RateLimiterPorIp rateLimiter;

    private long servico;
    private long outroServico;
    private long profissional;

    private ResultActions adminPost(String url, String json) throws Exception {
        return mvc.perform(post(url).with(user("adm").roles("ADMIN")).with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long id(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions agendarPublico(String json, String ip) throws Exception {
        return mvc.perform(post(URL)
                .with(req -> {
                    req.setRemoteAddr(ip);
                    return req;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private String payload(String nome, String whatsapp, long servicoId, long profissionalId, String inicio) {
        return "{\"nome\":\"" + nome + "\",\"whatsapp\":\"" + whatsapp + "\",\"servicoId\":" + servicoId
                + ",\"profissionalId\":" + profissionalId + ",\"inicio\":\"" + inicio + "\"}";
    }

    @BeforeEach
    void prepararDados() throws Exception {
        rateLimiter.limpar();
        servico = id(adminPost("/api/servicos", "{\"nome\":\"Manicure\",\"duracaoMinutos\":60,\"preco\":50.00}"));
        outroServico = id(adminPost("/api/servicos", "{\"nome\":\"Pedicure\",\"duracaoMinutos\":45,\"preco\":60.00}"));
        profissional = id(adminPost("/api/profissionais",
                "{\"nome\":\"Ana\",\"email\":\"ana.pub@ex.com\",\"servicoIds\":[" + servico + "]}"));
        adminPost("/api/profissionais/" + profissional + "/horarios",
                "{\"diaSemana\":\"MONDAY\",\"inicio\":\"09:00\",\"fim\":\"18:00\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void clienteLogadoAgendaNoProprioCadastroSemReaproveitarClienteDeTerceiro() throws Exception {
        clienteRepository.deleteAll();
        Cliente antigo = clienteRepository.save(new Cliente("Maria Antiga", null, "+5511999990000"));

        mvc.perform(post(URL)
                        .with(oidcLogin().idToken(t -> t.subject("g-1").claim("email", "maria@ex.com"))
                                .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE")))
                        .with(req -> {
                            req.setRemoteAddr("203.0.113.50");
                            return req;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload("Maria G", "+5511999990000", servico, profissional, DIA + "T09:00:00")))
                .andExpect(status().isCreated());

        assertThat(clienteRepository.count()).isEqualTo(2);
        Cliente propria = clienteRepository.findByGoogleSubject("g-1").orElseThrow();
        assertThat(propria.getId()).isNotEqualTo(antigo.getId());
        assertThat(propria.getEmail()).isEqualTo("maria@ex.com");
        assertThat(propria.getNome()).isEqualTo("Maria G");
        assertThat(antigo.getGoogleSubject()).isNull();
        assertThat(agendamentoRepository.findByClienteIdOrderByInicioDesc(propria.getId())).hasSize(1);
        assertThat(agendamentoRepository.findByClienteIdOrderByInicioDesc(antigo.getId())).isEmpty();
    }

    @Test
    void criaAgendamentoPublicoSemAutenticacaoECadastraClienteSemEmail() throws Exception {
        agendarPublico(payload(" Maria Silva ", "+5511999990000", servico, profissional, DIA + "T09:00:00"),
                "203.0.113.10")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.tokenPublico").isString())
                .andExpect(jsonPath("$.tokenPublico").isNotEmpty())
                .andExpect(jsonPath("$.clienteNome").value("Maria Silva"))
                .andExpect(jsonPath("$.whatsapp").value("+5511999990000"))
                .andExpect(jsonPath("$.servicoId").value(servico))
                .andExpect(jsonPath("$.servicoNome").value("Manicure"))
                .andExpect(jsonPath("$.profissionalId").value(profissional))
                .andExpect(jsonPath("$.profissionalNome").value("Ana"))
                .andExpect(jsonPath("$.inicio").value(DIA + "T09:00:00"))
                .andExpect(jsonPath("$.fim").value(DIA + "T10:00:00"))
                .andExpect(jsonPath("$.status").value("AGENDADO"))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.clienteId").doesNotExist());

        Cliente salvo = clienteRepository.findFirstByTelefoneOrderByIdAsc("+5511999990000").orElseThrow();
        assertThat(salvo.getNome()).isEqualTo("Maria Silva");
        assertThat(salvo.getEmail()).isNull();
        assertThat(salvo.getTelefone()).isEqualTo("+5511999990000");
    }

    @Test
    void reutilizaClienteExistentePeloWhatsappEPermiteMultiplosClientesSemEmail() throws Exception {
        long clientesAntes = clienteRepository.count();

        agendarPublico(payload("Maria", "+5549999991111", servico, profissional, DIA + "T09:00:00"),
                "203.0.113.11")
                .andExpect(status().isCreated());
        agendarPublico(payload("Maria Outro Nome", "+5549999991111", servico, profissional, DIA + "T10:00:00"),
                "203.0.113.11")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteNome").value("Maria"));
        agendarPublico(payload("Joana Fixo", "+551133334444", servico, profissional, DIA + "T11:00:00"),
                "203.0.113.12")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.whatsapp").value("+551133334444"));

        assertThat(clienteRepository.count()).isEqualTo(clientesAntes + 2);
    }

    @Test
    void reutilizaClienteCadastradoPeloAdminPreservandoEmail() throws Exception {
        adminPost("/api/clientes",
                "{\"nome\":\"Carla Admin\",\"email\":\"carla.admin@ex.com\",\"telefone\":\"+5521988887777\"}")
                .andExpect(status().isCreated());
        long clientesAntes = clienteRepository.count();

        agendarPublico(payload("Carla", "+5521988887777", servico, profissional, DIA + "T14:00:00"),
                "203.0.113.13")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.clienteNome").value("Carla Admin"));

        assertThat(clienteRepository.count()).isEqualTo(clientesAntes);
        Cliente cliente = clienteRepository.findFirstByTelefoneOrderByIdAsc("+5521988887777").orElseThrow();
        assertThat(cliente.getEmail()).isEqualTo("carla.admin@ex.com");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "11999990000",
        "+14155552671",
        "+55 (11) 99999-0000",
        "+5501999990000",
        "+5510999990000",
        "+5511899990000",
        "+551199990000",
        "+551112345678",
        "+55119999900001",
        ""
    })
    void rejeitaWhatsappForaDoPadraoE164Br(String whatsappInvalido) throws Exception {
        agendarPublico(payload("Maria", whatsappInvalido, servico, profissional, DIA + "T09:00:00"),
                "203.0.113.20")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.whatsapp").exists());
    }

    @Test
    void rejeitaCamposObrigatoriosAusentes() throws Exception {
        agendarPublico("{\"nome\":\" \",\"whatsapp\":\"+5511999990000\"}", "203.0.113.21")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos.nome").exists())
                .andExpect(jsonPath("$.campos.servicoId").exists())
                .andExpect(jsonPath("$.campos.profissionalId").exists())
                .andExpect(jsonPath("$.campos.inicio").exists());
    }

    @Test
    void reaproveitaRegrasDeAgendamentoENaoCriaClienteOrfaoEmFalha() throws Exception {
        agendarPublico(payload("Maria", "+5511999992222", servico, profissional, DIA + "T09:00:00"),
                "203.0.113.30")
                .andExpect(status().isCreated());

        // Conflito com agendamento ativo -> 409
        agendarPublico(payload("Outra", "+5511999993333", servico, profissional, DIA + "T09:30:00"),
                "203.0.113.31")
                .andExpect(status().isConflict());

        // Bloqueio de agenda -> 409
        adminPost("/api/bloqueios", "{\"profissionalId\":" + profissional + ",\"inicio\":\"" + DIA
                + "T13:00:00\",\"fim\":\"" + DIA + "T14:00:00\",\"motivo\":\"Almoço\"}")
                .andExpect(status().isCreated());
        agendarPublico(payload("Bloqueada", "+5511999994444", servico, profissional, DIA + "T13:00:00"),
                "203.0.113.32")
                .andExpect(status().isConflict());

        // Fora do horário de atendimento -> 422
        agendarPublico(payload("Tarde", "+5511999995555", servico, profissional, DIA + "T19:00:00"),
                "203.0.113.33")
                .andExpect(status().isUnprocessableEntity());

        // Serviço não atendido pelo profissional -> 422
        agendarPublico(payload("Outro", "+5511999996666", outroServico, profissional, DIA + "T11:00:00"),
                "203.0.113.34")
                .andExpect(status().isUnprocessableEntity());

        // Data no passado -> 422
        agendarPublico(payload("Passado", "+5511999997777", servico, profissional, "2020-01-06T10:00:00"),
                "203.0.113.35")
                .andExpect(status().isUnprocessableEntity());

        // Profissional ou serviço inexistente -> 422
        agendarPublico(payload("Inexistente", "+5511999998888", 999999L, profissional, DIA + "T11:00:00"),
                "203.0.113.36")
                .andExpect(status().isUnprocessableEntity());

        assertThat(clienteRepository.findFirstByTelefoneOrderByIdAsc("+5511999993333")).isEmpty();
        assertThat(clienteRepository.findFirstByTelefoneOrderByIdAsc("+5511999994444")).isEmpty();
        assertThat(clienteRepository.findFirstByTelefoneOrderByIdAsc("+5511999995555")).isEmpty();
        assertThat(clienteRepository.findFirstByTelefoneOrderByIdAsc("+5511999996666")).isEmpty();
        assertThat(clienteRepository.findFirstByTelefoneOrderByIdAsc("+5511999997777")).isEmpty();
        assertThat(clienteRepository.findFirstByTelefoneOrderByIdAsc("+5511999998888")).isEmpty();
    }

    @Test
    void aplicaRateLimitPorIpERetorna429ComRetryAfter() throws Exception {
        String ipLimitado = "198.51.100.10";
        String ipOutro = "198.51.100.20";

        for (int i = 0; i < 10; i++) {
            agendarPublico(payload("Spam", "invalido", servico, profissional, DIA + "T10:00:00"), ipLimitado)
                    .andExpect(status().isBadRequest());
        }

        agendarPublico(payload("Bloqueado", "+5511999990099", servico, profissional, DIA + "T15:00:00"), ipLimitado)
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.mensagem").exists());

        agendarPublico(payload("Outro IP", "+5511999990098", servico, profissional, DIA + "T15:00:00"), ipOutro)
                .andExpect(status().isCreated());
    }
}

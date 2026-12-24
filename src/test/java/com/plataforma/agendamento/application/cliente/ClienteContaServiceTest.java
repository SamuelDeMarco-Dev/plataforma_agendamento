package com.plataforma.agendamento.application.cliente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plataforma.agendamento.application.agendamento.AgendamentoService;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Vínculo da conta Google com o cadastro de cliente: só por e-mail verificado ou prova de posse do token. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ClienteContaServiceTest {

    private static final String WHATSAPP = "+5511999990000";

    @Autowired
    private ClienteContaService service;

    @Autowired
    private ClienteRepository clientes;

    @Autowired
    private AgendamentoRepository agendamentos;

    @Autowired
    private AgendamentoService agendamentoService;

    @Autowired
    private ProfissionalRepository profissionais;

    @Autowired
    private ServicoRepository servicos;

    private Agendamento agendarSemLogin(String whatsapp, String hora) {
        Servico servico = servicos.findAll().stream().findFirst()
                .orElseGet(() -> servicos.save(new Servico("Corte vínculo", null, 60, new BigDecimal("50.00"), true)));
        Profissional profissional = profissionais.findAll().stream().findFirst()
                .orElseGet(() -> profissionais.save(
                        new Profissional("Ana vínculo", "ana.vinculo@ex.com", true, Set.of(servico.getId()))));
        return agendamentos.save(new Agendamento(
                clientes.findFirstByTelefoneAndGoogleSubjectIsNullOrderByIdAsc(whatsapp)
                        .orElseGet(() -> clientes.save(new Cliente("Maria Antiga", null, whatsapp))),
                profissional, servico, LocalDateTime.parse("2099-01-05T" + hora)));
    }

    @Test
    void primeiroLoginSemCadastroNaoCriaClienteAteInformarWhatsapp() {
        assertThat(service.buscarConta("sub-1", "maria@ex.com")).isEmpty();
        assertThat(clientes.count()).isZero();

        Cliente criado = service.garantirConta("sub-1", "Maria@Ex.com", "Maria", WHATSAPP);

        assertThat(criado.getGoogleSubject()).isEqualTo("sub-1");
        assertThat(criado.getEmail()).isEqualTo("maria@ex.com");
        assertThat(criado.getTelefone()).isEqualTo(WHATSAPP);
        assertThat(service.buscarConta("sub-1", "maria@ex.com")).contains(criado);
    }

    @Test
    void whatsappDeTerceiroNuncaVinculaAoClienteExistente() {
        Cliente vitima = clientes.save(new Cliente("Maria Vítima", null, WHATSAPP));

        Cliente atacante = service.garantirConta("sub-atacante", "atacante@ex.com", "Atacante", WHATSAPP);

        assertThat(atacante.getId()).isNotEqualTo(vitima.getId());
        assertThat(vitima.getGoogleSubject()).isNull();
        assertThat(vitima.getNome()).isEqualTo("Maria Vítima");
        assertThat(service.buscarConta("sub-atacante", "atacante@ex.com")).contains(atacante);
    }

    @Test
    void whatsappDeTerceiroNaoMostraNemMoveAgendamentosAlheios() {
        Agendamento alheio = agendarSemLogin(WHATSAPP, "09:00:00");
        Cliente atacante = service.garantirConta("sub-atacante", "atacante@ex.com", "Atacante", WHATSAPP);

        assertThat(agendamentos.findByClienteIdOrderByInicioDesc(atacante.getId())).isEmpty();
        assertThat(alheio.getCliente().getId()).isNotEqualTo(atacante.getId());
        assertThat(service.atualizarPerfil("sub-atacante", "atacante@ex.com", "Atacante", WHATSAPP).getId())
                .isEqualTo(atacante.getId());
        assertThat(alheio.getCliente().getGoogleSubject()).isNull();
    }

    @Test
    void vinculaPeloEmailVerificadoIgualAoDoCadastro() {
        Cliente antigo = clientes.save(new Cliente("Maria", "maria@ex.com", WHATSAPP));

        assertThat(service.buscarConta("sub-1", "MARIA@ex.com")).contains(antigo);
        assertThat(antigo.getGoogleSubject()).isEqualTo("sub-1");
        assertThat(service.garantirConta("sub-1", "maria@ex.com", "Outro", "+5521977776666")).isSameAs(antigo);
    }

    @Test
    void emailJaVinculadoAOutraContaNaoEhAssumido() {
        Cliente dona = clientes.save(new Cliente("Maria", "maria@ex.com", WHATSAPP));
        dona.vincularGoogle("sub-dona");

        assertThat(service.buscarConta("sub-outra", "maria@ex.com")).isEmpty();
        Cliente outra = service.garantirConta("sub-outra", "maria@ex.com", "Outra", "+5521977776666");

        assertThat(outra.getId()).isNotEqualTo(dona.getId());
        assertThat(outra.getEmail()).isNull();
    }

    @Test
    void atualizaPerfilDaContaSemTocarEmOutroCadastroComMesmoNumero() {
        Cliente conta = service.garantirConta("sub-1", "a@ex.com", "A", WHATSAPP);
        Cliente outro = clientes.save(new Cliente("Outro", null, "+5511988887777"));

        Cliente atualizado = service.atualizarPerfil("sub-1", "a@ex.com", "Ana Nova", "+5511988887777");

        assertThat(atualizado.getId()).isEqualTo(conta.getId());
        assertThat(atualizado.getNome()).isEqualTo("Ana Nova");
        assertThat(outro.getNome()).isEqualTo("Outro");
        assertThat(outro.getGoogleSubject()).isNull();
    }

    @Test
    void whatsappInvalidoEhRecusado() {
        assertThatThrownBy(() -> service.garantirConta("sub-1", "a@ex.com", "A", "11999990000"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tokenAdicionaSoOAgendamentoOuTodosOsDoMesmoCliente() {
        Agendamento a1 = agendarSemLogin(WHATSAPP, "09:00:00");
        Agendamento a2 = agendarSemLogin(WHATSAPP, "11:00:00");
        Cliente conta = service.garantirConta("sub-1", "a@ex.com", "A", "+5521977776666");

        assertThat(service.adicionarAgendamentoPorToken("sub-1", "a@ex.com", a1.getTokenPublico(), false)).isEqualTo(1);
        assertThat(a1.getCliente().getId()).isEqualTo(conta.getId());
        assertThat(a2.getCliente().getId()).isNotEqualTo(conta.getId());

        assertThat(service.adicionarAgendamentoPorToken("sub-1", "a@ex.com", a2.getTokenPublico(), true)).isEqualTo(1);
        assertThat(a2.getCliente().getId()).isEqualTo(conta.getId());
        assertThat(service.adicionarAgendamentoPorToken("sub-1", "a@ex.com", a2.getTokenPublico(), true)).isZero();
    }

    @Test
    void tokenNaoMoveAgendamentoDeOutraContaNemSemPerfil() {
        Agendamento ag = agendarSemLogin(WHATSAPP, "09:00:00");
        assertThatThrownBy(() -> service.adicionarAgendamentoPorToken("sub-1", "a@ex.com", ag.getTokenPublico(), false))
                .isInstanceOf(PerfilIncompletoException.class);

        ag.getCliente().vincularGoogle("sub-dona");
        service.garantirConta("sub-1", "a@ex.com", "A", "+5521977776666");
        assertThatThrownBy(() -> service.adicionarAgendamentoPorToken("sub-1", "a@ex.com", ag.getTokenPublico(), true))
                .isInstanceOf(AgendamentoDeOutraContaException.class);
    }
}

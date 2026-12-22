package com.plataforma.agendamento.application.notificacao;

import static org.assertj.core.api.Assertions.assertThat;

import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.domain.notificacao.TipoNotificacao;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import com.plataforma.agendamento.infrastructure.notificacao.NotificacaoWhatsAppRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Envio automático com provedor falso: confirmação, lembrete 24h e ausência de reenvio duplicado.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
@Import(NotificacaoWhatsAppServiceTest.FalsoConfig.class)
class NotificacaoWhatsAppServiceTest {

    /** Provedor falso que apenas registra as mensagens. */
    static class NotificadorFalso implements NotificadorWhatsApp {
        private final List<String> enviadas = new ArrayList<>();
        private boolean aceitar = true;
        private boolean falhar;

        @Override
        public boolean enviar(String telefone, String texto) {
            if (falhar) {
                throw new IllegalStateException("rede");
            }
            enviadas.add(telefone + ": " + texto);
            return aceitar;
        }
    }

    /** Registra o provedor falso, simulando a Cloud API configurada. */
    @TestConfiguration
    static class FalsoConfig {
        @Bean
        NotificadorFalso notificadorFalso() {
            return new NotificadorFalso();
        }
    }

    @Autowired
    private NotificacaoWhatsAppService service;
    @Autowired
    private NotificacaoWhatsAppAgendador agendador;
    @Autowired
    private NotificadorFalso falso;
    @Autowired
    private AgendamentoRepository agendamentos;
    @Autowired
    private ClienteRepository clientes;
    @Autowired
    private ProfissionalRepository profissionais;
    @Autowired
    private ServicoRepository servicos;
    @Autowired
    private NotificacaoWhatsAppRepository registros;
    @Autowired
    private EstabelecimentoService estabelecimentos;
    @Autowired
    private Clock clock;

    private Cliente cliente;
    private Profissional profissional;
    private Servico servico;

    @BeforeEach
    void preparar() {
        falso.enviadas.clear();
        falso.aceitar = true;
        falso.falhar = false;
        Estabelecimento est = estabelecimentos.obter();
        estabelecimentos.atualizar(est.getNome(), est.getDescricao(), est.getEndereco(),
                null, est.getLogoUrl(), est.getFusoHorario(), est.getCorDestaque());
        cliente = clientes.save(new Cliente("Maria", null, "(49) 99931-3662"));
        servico = servicos.save(new Servico("Corte", null, 30, new BigDecimal("50.00"), true));
        profissional = profissionais.save(new Profissional("Bia", "bia.notif@ex.com", true, Set.of()));
    }

    private Agendamento agendar(LocalDateTime inicio) {
        return agendamentos.save(new Agendamento(cliente, profissional, servico, inicio));
    }

    @Test
    void enviaConfirmacaoUmaUnicaVez() {
        Agendamento a = agendar(LocalDateTime.now(clock).plusDays(3));

        assertThat(service.automaticoAtivo()).isTrue();
        assertThat(service.enviarConfirmacao(a.getId())).isTrue();
        assertThat(service.enviarConfirmacao(a.getId())).isFalse();

        assertThat(falso.enviadas).hasSize(1);
        assertThat(falso.enviadas.get(0)).startsWith("5549999313662: Olá, Maria!")
                .contains("Corte")
                .contains("/agendamento/" + a.getTokenPublico());
        assertThat(registros.existsByAgendamentoIdAndTipo(a.getId(), TipoNotificacao.CONFIRMACAO)).isTrue();
    }

    @Test
    void enviaLembreteApenasDentroDe24hESemDuplicar() {
        Agendamento proximo = agendar(LocalDateTime.now(clock).plusHours(5));
        agendar(LocalDateTime.now(clock).plusDays(3));
        Agendamento cancelado = agendar(LocalDateTime.now(clock).plusHours(6));
        cancelado.cancelar();
        agendamentos.save(cancelado);

        assertThat(service.enviarLembretes()).isEqualTo(1);
        assertThat(service.enviarLembretes()).isZero();

        assertThat(falso.enviadas).hasSize(1);
        assertThat(falso.enviadas.get(0)).contains("Lembrete")
                .contains("/agendamento/" + proximo.getTokenPublico());
        assertThat(registros.existsByAgendamentoIdAndTipo(proximo.getId(), TipoNotificacao.LEMBRETE)).isTrue();
    }

    @Test
    void recusaOuFalhaDoProvedorNaoRegistraEnvio() {
        Agendamento a = agendar(LocalDateTime.now(clock).plusHours(2));

        falso.aceitar = false;
        assertThat(service.enviarConfirmacao(a.getId())).isFalse();
        falso.aceitar = true;
        falso.falhar = true;
        assertThat(service.enviarConfirmacao(a.getId())).isFalse();
        assertThat(registros.existsByAgendamentoIdAndTipo(a.getId(), TipoNotificacao.CONFIRMACAO)).isFalse();

        falso.falhar = false;
        assertThat(service.enviarConfirmacao(a.getId())).isTrue();
    }

    @Test
    void ignoraAgendamentoInexistenteEClienteSemTelefone() {
        assertThat(service.enviarConfirmacao(-1L)).isFalse();
        Cliente semTelefone = clientes.save(new Cliente("Sem", null, "sem telefone"));
        Agendamento a = agendamentos.save(new Agendamento(semTelefone, profissional, servico,
                LocalDateTime.now(clock).plusHours(2)));
        assertThat(service.enviarConfirmacao(a.getId())).isFalse();
        assertThat(falso.enviadas).isEmpty();
    }

    @Test
    void agendadorDisparaConfirmacaoELembretesSemPropagarErros() {
        Agendamento a = agendar(LocalDateTime.now(clock).plusHours(3));

        agendador.aoCriar(new AgendamentoCriadoEvent(a.getId()));
        agendador.lembretes();
        assertThat(falso.enviadas).hasSize(2);

        falso.falhar = true;
        agendador.aoCriar(new AgendamentoCriadoEvent(-5L));
        agendador.lembretes();
    }

    @Test
    void enviaAvisoAoDonoQuandoWhatsappConfiguradoESemDuplicar() {
        Estabelecimento est = estabelecimentos.obter();
        estabelecimentos.atualizar(est.getNome(), est.getDescricao(), est.getEndereco(),
                "(49) 98888-7777", est.getLogoUrl(), est.getFusoHorario(), est.getCorDestaque());
        Agendamento a = agendar(LocalDateTime.now(clock).plusDays(2));

        assertThat(service.enviarAvisoDono(a.getId())).isTrue();
        assertThat(service.enviarAvisoDono(a.getId())).isFalse();

        assertThat(falso.enviadas).hasSize(1);
        assertThat(falso.enviadas.get(0))
                .startsWith("5549988887777: Novo agendamento")
                .contains("Maria", "Corte", "Bia");
        assertThat(registros.existsByAgendamentoIdAndTipo(a.getId(), TipoNotificacao.AVISO_DONO)).isTrue();
    }

    @Test
    void agendadorEnviaConfirmacaoEAvisoDonoQuandoEstabelecimentoTemWhatsapp() {
        Estabelecimento est = estabelecimentos.obter();
        estabelecimentos.atualizar(est.getNome(), est.getDescricao(), est.getEndereco(),
                "(49) 98888-7777", est.getLogoUrl(), est.getFusoHorario(), est.getCorDestaque());
        Agendamento a = agendar(LocalDateTime.now(clock).plusDays(2));

        agendador.aoCriar(new AgendamentoCriadoEvent(a.getId()));

        assertThat(falso.enviadas).hasSize(2);
        assertThat(falso.enviadas.get(0)).startsWith("5549999313662:");
        assertThat(falso.enviadas.get(1)).startsWith("5549988887777: Novo agendamento");
        assertThat(registros.existsByAgendamentoIdAndTipo(a.getId(), TipoNotificacao.CONFIRMACAO)).isTrue();
        assertThat(registros.existsByAgendamentoIdAndTipo(a.getId(), TipoNotificacao.AVISO_DONO)).isTrue();
    }

    @Test
    void naoEnviaAvisoDonoSemWhatsappDoEstabelecimentoOuInexistente() {
        Agendamento a = agendar(LocalDateTime.now(clock).plusDays(2));
        assertThat(service.enviarAvisoDono(a.getId())).isFalse();
        assertThat(service.enviarAvisoDono(-99L)).isFalse();
        assertThat(falso.enviadas).isEmpty();
    }
}

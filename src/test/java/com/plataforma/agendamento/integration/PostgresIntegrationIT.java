package com.plataforma.agendamento.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.plataforma.agendamento.domain.HorarioAtendimento;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.domain.usuario.Usuario;
import com.plataforma.agendamento.infrastructure.HorarioAtendimentoRepository;
import com.plataforma.agendamento.infrastructure.ProfissionalRepository;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Teste de integração com PostgreSQL 16 real (Testcontainers).
 *
 * <p>Valida que as migrations Flyway foram aplicadas no banco real e que os repositórios
 * persistem/consultam corretamente (perfil {@code it}, executado pelo Failsafe no {@code verify}).
 */
@SpringBootTest
@ActiveProfiles("it")
@Testcontainers
class PostgresIntegrationIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ServicoRepository servicoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ProfissionalRepository profissionalRepository;

    @Autowired
    private HorarioAtendimentoRepository horarioAtendimentoRepository;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    /**
     * Garante que o container é PostgreSQL 16 e que todas as migrations Flyway (V1..V15) foram aplicadas.
     */
    @Test
    void deveAplicarMigrationsFlywayNoPostgres16() {
        String versao = jdbcTemplate.queryForObject("select version()", String.class);
        assertThat(versao).contains("PostgreSQL 16");

        List<String> migrations = jdbcTemplate.queryForList(
                "select version from flyway_schema_history where success = true order by installed_rank",
                String.class);
        assertThat(migrations).containsExactly(
                "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15");
    }

    /**
     * Persiste e consulta um serviço, confirmando o mapeamento JPA no PostgreSQL real.
     */
    @Test
    void repositorioServicoDevePersistirEConsultar() {
        Servico salvo = servicoRepository.save(
                new Servico("Manicure", "Corte e esmaltação", 60, new BigDecimal("45.00"), true));

        assertThat(salvo.getId()).isNotNull();
        assertThat(servicoRepository.findById(salvo.getId())).get()
                .satisfies(s -> {
                    assertThat(s.getNome()).isEqualTo("Manicure");
                    assertThat(s.getDuracaoMinutos()).isEqualTo(60);
                    assertThat(s.getPreco()).isEqualByComparingTo("45.00");
                    assertThat(s.isAtivo()).isTrue();
                });
    }

    /**
     * Persiste e consulta um cliente, exercitando as consultas por e-mail (case-insensitive).
     */
    @Test
    void repositorioClienteDevePersistirEConsultarPorEmail() {
        clienteRepository.save(new Cliente("Ana Lima", "ana.lima@example.com", "11999990000"));

        assertThat(clienteRepository.existsByEmailIgnoreCase("ANA.LIMA@EXAMPLE.COM")).isTrue();
        Cliente outro = clienteRepository.save(new Cliente("Bia Souza", "bia@example.com", "11888880000"));
        assertThat(clienteRepository.existsByEmailIgnoreCaseAndIdNot("bia@example.com", outro.getId())).isFalse();
    }

    /**
     * Persiste profissional com serviços atendidos e seu horário de atendimento (tabelas V3).
     */
    @Test
    void repositorioProfissionalEHorarioDevemPersistir() {
        Servico servico = servicoRepository.save(
                new Servico("Pedicure", null, 50, new BigDecimal("55.00"), true));
        Profissional profissional = profissionalRepository.save(
                new Profissional("Carlos", "carlos.prof@example.com", true, Set.of(servico.getId())));

        assertThat(profissionalRepository.existsByEmailIgnoreCase("CARLOS.PROF@EXAMPLE.COM")).isTrue();
        assertThat(profissionalRepository.findById(profissional.getId())).get()
                .satisfies(p -> assertThat(p.getServicoIds()).contains(servico.getId()));

        HorarioAtendimento horario = horarioAtendimentoRepository.save(
                new HorarioAtendimento(profissional, DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(18, 0)));

        assertThat(horario.getId()).isNotNull();
        assertThat(horarioAtendimentoRepository
                .findByProfissionalIdOrderByDiaSemanaAscInicioAsc(profissional.getId()))
                .hasSize(1)
                .first()
                .satisfies(h -> {
                    assertThat(h.getDiaSemana()).isEqualTo(DayOfWeek.MONDAY);
                    assertThat(h.getInicio()).isEqualTo(LocalTime.of(9, 0));
                    assertThat(h.getFim()).isEqualTo(LocalTime.of(18, 0));
                });
        assertThat(horarioAtendimentoRepository.findByIdAndProfissionalId(horario.getId(), profissional.getId()))
                .isPresent();
    }

    /**
     * Persiste um agendamento e valida a consulta de sobreposição contra o PostgreSQL real.
     */
    @Test
    void repositorioAgendamentoDevePersistirEDetectarSobreposicao() {
        Cliente cliente = clienteRepository.save(new Cliente("Duda", "duda.ag@example.com", "11777770000"));
        Servico servico = servicoRepository.save(
                new Servico("Esmaltação", null, 30, new BigDecimal("30.00"), true));
        Profissional profissional = profissionalRepository.save(
                new Profissional("Eva", "eva.prof@example.com", true, Set.of(servico.getId())));

        LocalDateTime inicio = LocalDateTime.of(2026, 6, 10, 10, 0);
        Agendamento agendamento = agendamentoRepository.save(
                new Agendamento(cliente, profissional, servico, inicio));

        assertThat(agendamento.getId()).isNotNull();
        assertThat(agendamento.getTokenPublico()).isNotBlank();
        assertThat(agendamentoRepository.findByTokenPublico(agendamento.getTokenPublico())).isPresent();
        assertThat(agendamento.getFim()).isEqualTo(inicio.plusMinutes(30));
        assertThat(agendamento.getStatus()).isEqualTo(StatusAgendamento.AGENDADO);

        boolean conflita = agendamentoRepository.existeSobreposicao(
                profissional.getId(), StatusAgendamento.AGENDADO, inicio.plusMinutes(10), inicio.plusMinutes(40));
        assertThat(conflita).isTrue();

        boolean livre = agendamentoRepository.existeSobreposicao(
                profissional.getId(), StatusAgendamento.AGENDADO, inicio.plusMinutes(30), inicio.plusMinutes(60));
        assertThat(livre).isFalse();

        boolean ignorandoProprio = agendamentoRepository.existeSobreposicaoExceto(
                profissional.getId(), StatusAgendamento.AGENDADO, inicio, agendamento.getFim(), agendamento.getId());
        assertThat(ignorandoProprio).isFalse();
    }

    /**
     * Persiste um usuário e consulta por e-mail, confirmando as migrations V6/V8 (login Google SSO).
     */
    @Test
    void repositorioUsuarioDevePersistirEConsultarPorEmail() {
        Usuario usuario = new Usuario("admin.it@example.com", "Admin IT", Papel.ADMIN);
        usuarioRepository.save(usuario);

        assertThat(usuarioRepository.existsByEmail("admin.it@example.com")).isTrue();
        assertThat(usuarioRepository.findByEmail("admin.it@example.com")).get()
                .satisfies(u -> {
                    assertThat(u.getEmail()).isEqualTo("admin.it@example.com");
                    assertThat(u.getNome()).isEqualTo("Admin IT");
                    assertThat(u.getPapel()).isEqualTo(Papel.ADMIN);
                });
        assertThat(usuarioRepository.findByEmail("inexistente@example.com")).isEmpty();
    }
}

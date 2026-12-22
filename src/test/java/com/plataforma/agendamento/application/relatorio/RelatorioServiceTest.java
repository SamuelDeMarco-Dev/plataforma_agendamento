package com.plataforma.agendamento.application.relatorio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.springframework.test.context.ActiveProfiles;

/**
 * Testes de integração do {@link RelatorioService}: faturamento realizado/previsto, serviços mais
 * procurados, taxas de faltas e cancelamentos, clientes recorrentes, filtro por profissional e CSV.
 */
@SpringBootTest
@ActiveProfiles("test")
class RelatorioServiceTest {

    @Autowired
    private RelatorioService relatorioService;

    @Autowired
    private AgendamentoRepository agendamentoRepository;

    @Autowired
    private ProfissionalRepository profissionalRepository;

    @Autowired
    private ServicoRepository servicoRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    private Servico manicure;
    private Servico pedicure;
    private Profissional ana;
    private Profissional bia;
    private Cliente maria;
    private Cliente julia;

    @BeforeEach
    void preparar() {
        limpar();
        manicure = servicoRepository.save(new Servico("Manicure", null, 45, new BigDecimal("60.00"), true));
        pedicure = servicoRepository.save(new Servico("Pedicure", null, 60, new BigDecimal("100.00"), true));
        ana = profissionalRepository.save(new Profissional("Ana", "ana.rel@ex.com", true,
                Set.of(manicure.getId(), pedicure.getId())));
        bia = profissionalRepository.save(new Profissional("Bia", "bia.rel@ex.com", true,
                Set.of(manicure.getId(), pedicure.getId())));
        maria = clienteRepository.save(new Cliente("Maria Silva", "maria.rel@ex.com", "(11) 99999-1111"));
        julia = clienteRepository.save(new Cliente("Julia Costa", "julia.rel@ex.com", "(11) 98888-2222"));
    }

    @AfterEach
    void limpar() {
        agendamentoRepository.deleteAll();
        profissionalRepository.deleteAll();
        servicoRepository.deleteAll();
        clienteRepository.deleteAll();
    }

    @Test
    void consolidaFaturamentoServicosTaxasEClientesRecorrentesNoPeriodo() {
        LocalDate inicio = LocalDate.of(2026, 5, 1);
        LocalDate fim = LocalDate.of(2026, 5, 31);

        // 1) Maria - Manicure - CONCLUIDO (dia 10) -> R$ 60 realizado e previsto
        Agendamento a1 = agendamentoRepository.save(
                new Agendamento(maria, ana, manicure, LocalDateTime.of(2026, 5, 10, 9, 0)));
        a1.concluir();
        agendamentoRepository.save(a1);

        // 2) Maria - Pedicure - CONCLUIDO (dia 12) -> R$ 100 realizado e previsto
        Agendamento a2 = agendamentoRepository.save(
                new Agendamento(maria, ana, pedicure, LocalDateTime.of(2026, 5, 12, 10, 0)));
        a2.concluir();
        agendamentoRepository.save(a2);

        // 3) Maria - Manicure - AGENDADO (dia 20) -> R$ 60 previsto (a realizar)
        agendamentoRepository.save(
                new Agendamento(maria, bia, manicure, LocalDateTime.of(2026, 5, 20, 14, 0)));

        // 4) Julia - Manicure - CANCELADO (dia 12)
        Agendamento a4 = agendamentoRepository.save(
                new Agendamento(julia, ana, manicure, LocalDateTime.of(2026, 5, 12, 15, 0)));
        a4.cancelar();
        agendamentoRepository.save(a4);

        // 5) Julia - Pedicure - NAO_COMPARECEU (dia 15)
        Agendamento a5 = agendamentoRepository.save(
                new Agendamento(julia, bia, pedicure, LocalDateTime.of(2026, 5, 15, 16, 0)));
        a5.marcarNaoCompareceu();
        agendamentoRepository.save(a5);

        // Cliente com apenas 1 visita (não recorrente)
        Cliente carla = clienteRepository.save(new Cliente("Carla Dias", null, "+5511977773333"));
        agendamentoRepository.save(
                new Agendamento(carla, ana, manicure, LocalDateTime.of(2026, 5, 15, 11, 0)));

        // Fora do período (abril) - deve ser ignorado
        agendamentoRepository.save(
                new Agendamento(maria, ana, pedicure, LocalDateTime.of(2026, 4, 30, 18, 0)));

        RelatorioPeriodo rel = relatorioService.gerar(inicio, fim, null);

        assertThat(rel.totalAgendamentos()).isEqualTo(6);
        assertThat(rel.concluidos()).isEqualTo(2);
        assertThat(rel.agendados()).isEqualTo(2);
        assertThat(rel.cancelados()).isEqualTo(1);
        assertThat(rel.naoCompareceram()).isEqualTo(1);

        // Realizado = 60 + 100 = 160; Previsto = 160 + 60 + 60 = 280; A realizar = 120; Ticket médio = 80
        assertThat(rel.faturamentoRealizado()).isEqualByComparingTo("160.00");
        assertThat(rel.faturamentoPrevisto()).isEqualByComparingTo("280.00");
        assertThat(rel.faturamentoARealizar()).isEqualByComparingTo("120.00");
        assertThat(rel.ticketMedio()).isEqualByComparingTo("80.00");

        // Taxas: 1/6 = 16.7%, 1/6 = 16.7%, 2/6 = 33.3%
        assertThat(rel.taxaFaltas()).isEqualByComparingTo("16.7");
        assertThat(rel.taxaCancelamentos()).isEqualByComparingTo("16.7");
        assertThat(rel.taxaConclusao()).isEqualByComparingTo("33.3");

        // Faturamento por dia (dias 10, 12, 15, 20)
        assertThat(rel.faturamentoPorDia()).hasSize(4);
        assertThat(rel.faturamentoPorDia().get(0).data()).isEqualTo(LocalDate.of(2026, 5, 10));
        assertThat(rel.faturamentoPorDia().get(0).faturamentoRealizado()).isEqualByComparingTo("60.00");

        // Serviços mais procurados: Manicure (4), Pedicure (2)
        assertThat(rel.servicosMaisProcurados()).hasSize(2);
        assertThat(rel.servicosMaisProcurados().get(0).servicoNome()).isEqualTo("Manicure");
        assertThat(rel.servicosMaisProcurados().get(0).quantidade()).isEqualTo(4);
        assertThat(rel.servicosMaisProcurados().get(0).concluidos()).isEqualTo(1);
        assertThat(rel.servicosMaisProcurados().get(0).faturamentoRealizado()).isEqualByComparingTo("60.00");
        assertThat(rel.servicosMaisProcurados().get(0).faturamentoPrevisto()).isEqualByComparingTo("180.00");
        assertThat(rel.servicosMaisProcurados().get(1).servicoNome()).isEqualTo("Pedicure");
        assertThat(rel.servicosMaisProcurados().get(1).quantidade()).isEqualTo(2);

        // Clientes recorrentes: Maria (3 visitas, R$ 160), Julia (2 visitas, R$ 0); Carla fora (1 visita)
        assertThat(rel.totalClientesUnicos()).isEqualTo(3);
        assertThat(rel.taxaRecorrencia()).isEqualByComparingTo("66.7");
        assertThat(rel.clientesRecorrentes()).hasSize(2);
        assertThat(rel.clientesRecorrentes().get(0).clienteNome()).isEqualTo("Maria Silva");
        assertThat(rel.clientesRecorrentes().get(0).totalAgendamentos()).isEqualTo(3);
        assertThat(rel.clientesRecorrentes().get(0).valorGasto()).isEqualByComparingTo("160.00");
        assertThat(rel.clientesRecorrentes().get(1).clienteNome()).isEqualTo("Julia Costa");
        assertThat(rel.clientesRecorrentes().get(1).cancelados()).isEqualTo(1);
        assertThat(rel.clientesRecorrentes().get(1).faltas()).isEqualTo(1);

        // Filtro por profissional (Bia: apenas a3 e a5)
        RelatorioPeriodo relBia = relatorioService.gerar(inicio, fim, bia.getId());
        assertThat(relBia.totalAgendamentos()).isEqualTo(2);
        assertThat(relBia.agendados()).isEqualTo(1);
        assertThat(relBia.naoCompareceram()).isEqualTo(1);
        assertThat(relBia.taxaFaltas()).isEqualByComparingTo("50.0");
    }

    @Test
    void periodoVazioRetornaZerosEPeriodoInvalidoLancaExcecao() {
        RelatorioPeriodo vazio = relatorioService.gerar(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), null);

        assertThat(vazio.totalAgendamentos()).isZero();
        assertThat(vazio.faturamentoRealizado()).isEqualByComparingTo("0.00");
        assertThat(vazio.faturamentoPrevisto()).isEqualByComparingTo("0.00");
        assertThat(vazio.ticketMedio()).isEqualByComparingTo("0.00");
        assertThat(vazio.taxaFaltas()).isEqualByComparingTo("0.0");
        assertThat(vazio.taxaCancelamentos()).isEqualByComparingTo("0.0");
        assertThat(vazio.taxaRecorrencia()).isEqualByComparingTo("0.0");
        assertThat(vazio.faturamentoPorDia()).isEmpty();
        assertThat(vazio.servicosMaisProcurados()).isEmpty();
        assertThat(vazio.clientesRecorrentes()).isEmpty();

        assertThatThrownBy(() -> relatorioService.gerar(null, LocalDate.of(2026, 1, 1), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> relatorioService.gerar(
                LocalDate.of(2026, 2, 10), LocalDate.of(2026, 2, 1), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exportaCsvComBomSecoesEEscapeContraFormula() {
        Cliente formula = clienteRepository.save(new Cliente("=SUM(A1), \"VIP\"", null, "+5511999990000"));
        Agendamento a1 = agendamentoRepository.save(
                new Agendamento(formula, ana, manicure, LocalDateTime.of(2026, 6, 5, 10, 0)));
        a1.concluir();
        agendamentoRepository.save(a1);
        agendamentoRepository.save(
                new Agendamento(formula, ana, manicure, LocalDateTime.of(2026, 6, 6, 11, 0)));

        String csv = relatorioService.exportarCsv(
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), null);

        assertThat(csv).startsWith("\uFEFFRESUMO DO PERIODO");
        assertThat(csv).contains("Faturamento realizado (R$),60.00");
        assertThat(csv).contains("Faturamento previsto (R$),120.00");
        assertThat(csv).contains("SERVICOS MAIS PROCURADOS");
        assertThat(csv).contains("CLIENTES RECORRENTES");
        assertThat(csv).contains("AGENDAMENTOS DO PERIODO");
        assertThat(csv).contains("\"'=SUM(A1), \"\"VIP\"\"\"");
        assertThat(csv).contains("'+5511999990000");

        assertThat(RelatorioService.escaparCsv(null)).isEmpty();
        assertThat(RelatorioService.escaparCsv("normal")).isEqualTo("normal");
        assertThat(RelatorioService.escaparCsv("@cmd")).isEqualTo("'@cmd");
        assertThat(RelatorioService.escaparCsv("-1+1")).isEqualTo("'-1+1");
        assertThat(RelatorioService.escaparCsv("a\nb")).isEqualTo("\"a\nb\"");
    }
}

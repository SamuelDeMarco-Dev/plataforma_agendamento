package com.plataforma.agendamento.application.relatorio;

import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gera relatórios gerenciais por período (faturamento realizado e previsto, serviços mais procurados,
 * taxas de faltas e cancelamentos, clientes recorrentes) e exportação em CSV.
 */
@Service
@Transactional(readOnly = true)
public class RelatorioService {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal ZERO_MOEDA = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal ZERO_PERCENTUAL = BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);
    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA_BR = DateTimeFormatter.ofPattern("HH:mm");
    private static final String UTF8_BOM = "\uFEFF";

    private final AgendamentoRepository agendamentos;

    /**
     * Cria o serviço de relatórios.
     *
     * @param agendamentos repositório de agendamentos
     */
    public RelatorioService(AgendamentoRepository agendamentos) {
        this.agendamentos = agendamentos;
    }

    /**
     * Consolida as métricas de agendamentos no período informado (datas inclusivas).
     *
     * @param dataInicio data inicial do período (obrigatória)
     * @param dataFim data final do período (obrigatória, maior ou igual à inicial)
     * @param profissionalId filtro opcional por profissional
     * @return relatório consolidado
     * @throws IllegalArgumentException se o período for nulo ou invertido
     */
    public RelatorioPeriodo gerar(LocalDate dataInicio, LocalDate dataFim, Long profissionalId) {
        validarPeriodo(dataInicio, dataFim);
        List<Agendamento> lista = buscarNoPeriodo(dataInicio, dataFim, profissionalId);
        return consolidar(dataInicio, dataFim, lista);
    }

    /**
     * Exporta o relatório do período e o detalhamento dos agendamentos em formato CSV UTF-8 (com BOM).
     *
     * @param dataInicio data inicial do período (inclusive)
     * @param dataFim data final do período (inclusive)
     * @param profissionalId filtro opcional por profissional
     * @return conteúdo CSV pronto para download
     * @throws IllegalArgumentException se o período for nulo ou invertido
     */
    public String exportarCsv(LocalDate dataInicio, LocalDate dataFim, Long profissionalId) {
        validarPeriodo(dataInicio, dataFim);
        List<Agendamento> lista = buscarNoPeriodo(dataInicio, dataFim, profissionalId);
        RelatorioPeriodo rel = consolidar(dataInicio, dataFim, lista);

        StringBuilder csv = new StringBuilder(UTF8_BOM);
        csv.append("RESUMO DO PERIODO\r\n");
        linhaCsv(csv, "Indicador", "Valor");
        linhaCsv(csv, "Periodo", DATA_BR.format(rel.dataInicio()) + " a " + DATA_BR.format(rel.dataFim()));
        linhaCsv(csv, "Total de agendamentos", String.valueOf(rel.totalAgendamentos()));
        linhaCsv(csv, "Agendados", String.valueOf(rel.agendados()));
        linhaCsv(csv, "Concluidos", String.valueOf(rel.concluidos()));
        linhaCsv(csv, "Cancelados", String.valueOf(rel.cancelados()));
        linhaCsv(csv, "Faltas (nao compareceu)", String.valueOf(rel.naoCompareceram()));
        linhaCsv(csv, "Taxa de faltas (%)", formatarDecimal(rel.taxaFaltas()));
        linhaCsv(csv, "Taxa de cancelamentos (%)", formatarDecimal(rel.taxaCancelamentos()));
        linhaCsv(csv, "Taxa de conclusao (%)", formatarDecimal(rel.taxaConclusao()));
        linhaCsv(csv, "Faturamento realizado (R$)", formatarDecimal(rel.faturamentoRealizado()));
        linhaCsv(csv, "Faturamento previsto (R$)", formatarDecimal(rel.faturamentoPrevisto()));
        linhaCsv(csv, "Faturamento a realizar (R$)", formatarDecimal(rel.faturamentoARealizar()));
        linhaCsv(csv, "Ticket medio (R$)", formatarDecimal(rel.ticketMedio()));
        linhaCsv(csv, "Clientes unicos", String.valueOf(rel.totalClientesUnicos()));
        linhaCsv(csv, "Clientes recorrentes", String.valueOf(rel.clientesRecorrentes().size()));
        linhaCsv(csv, "Taxa de recorrencia (%)", formatarDecimal(rel.taxaRecorrencia()));

        csv.append("\r\nSERVICOS MAIS PROCURADOS\r\n");
        linhaCsv(csv, "Servico", "Agendamentos", "Concluidos", "Participacao (%)",
                "Faturamento realizado (R$)", "Faturamento previsto (R$)");
        for (ServicoProcurado s : rel.servicosMaisProcurados()) {
            linhaCsv(csv, s.servicoNome(), String.valueOf(s.quantidade()), String.valueOf(s.concluidos()),
                    formatarDecimal(s.participacaoPercentual()), formatarDecimal(s.faturamentoRealizado()),
                    formatarDecimal(s.faturamentoPrevisto()));
        }

        csv.append("\r\nCLIENTES RECORRENTES\r\n");
        linhaCsv(csv, "Cliente", "Telefone", "Agendamentos", "Concluidos", "Cancelados",
                "Faltas", "Valor gasto (R$)", "Ultimo agendamento");
        for (ClienteRecorrente c : rel.clientesRecorrentes()) {
            linhaCsv(csv, c.clienteNome(), c.clienteTelefone() != null ? c.clienteTelefone() : "",
                    String.valueOf(c.totalAgendamentos()), String.valueOf(c.concluidos()),
                    String.valueOf(c.cancelados()), String.valueOf(c.faltas()),
                    formatarDecimal(c.valorGasto()),
                    DATA_BR.format(c.ultimoAgendamento()) + " " + HORA_BR.format(c.ultimoAgendamento()));
        }

        csv.append("\r\nAGENDAMENTOS DO PERIODO\r\n");
        linhaCsv(csv, "Data", "Hora", "Cliente", "Telefone", "Servico", "Profissional", "Status", "Valor (R$)");
        for (Agendamento a : lista) {
            linhaCsv(csv,
                    DATA_BR.format(a.getInicio()),
                    HORA_BR.format(a.getInicio()),
                    a.getCliente().getNome(),
                    a.getCliente().getTelefone() != null ? a.getCliente().getTelefone() : "",
                    a.getServico().getNome(),
                    a.getProfissional().getNome(),
                    rotuloStatus(a.getStatus()),
                    formatarDecimal(a.getServico().getPreco()));
        }
        return csv.toString();
    }

    private List<Agendamento> buscarNoPeriodo(LocalDate dataInicio, LocalDate dataFim, Long profissionalId) {
        return agendamentos.findNoPeriodo(
                dataInicio.atStartOfDay(),
                dataFim.plusDays(1).atStartOfDay(),
                profissionalId);
    }

    private RelatorioPeriodo consolidar(LocalDate dataInicio, LocalDate dataFim, List<Agendamento> lista) {
        long agendados = 0;
        long concluidos = 0;
        long cancelados = 0;
        long naoCompareceram = 0;
        BigDecimal faturamentoRealizado = ZERO_MOEDA;
        BigDecimal faturamentoPrevisto = ZERO_MOEDA;

        Map<LocalDate, AcumuladorDia> porDia = new TreeMap<>();
        Map<Long, AcumuladorServico> porServico = new LinkedHashMap<>();
        Map<Long, AcumuladorCliente> porCliente = new LinkedHashMap<>();

        for (Agendamento a : lista) {
            BigDecimal preco = a.getServico().getPreco();
            StatusAgendamento status = a.getStatus();
            if (status == StatusAgendamento.AGENDADO) {
                agendados++;
                faturamentoPrevisto = faturamentoPrevisto.add(preco);
            } else if (status == StatusAgendamento.CONCLUIDO) {
                concluidos++;
                faturamentoPrevisto = faturamentoPrevisto.add(preco);
                faturamentoRealizado = faturamentoRealizado.add(preco);
            } else if (status == StatusAgendamento.CANCELADO) {
                cancelados++;
            } else if (status == StatusAgendamento.NAO_COMPARECEU) {
                naoCompareceram++;
            }

            LocalDate dia = a.getInicio().toLocalDate();
            porDia.computeIfAbsent(dia, AcumuladorDia::new).registrar(status, preco);

            Long servicoId = a.getServico().getId();
            porServico.computeIfAbsent(servicoId,
                    id -> new AcumuladorServico(id, a.getServico().getNome())).registrar(status, preco);

            Long clienteId = a.getCliente().getId();
            porCliente.computeIfAbsent(clienteId,
                    id -> new AcumuladorCliente(id, a.getCliente().getNome(), a.getCliente().getTelefone()))
                    .registrar(status, preco, a.getInicio());
        }

        long total = lista.size();
        BigDecimal faturamentoARealizar = faturamentoPrevisto.subtract(faturamentoRealizado);
        BigDecimal ticketMedio = concluidos > 0
                ? faturamentoRealizado.divide(BigDecimal.valueOf(concluidos), 2, RoundingMode.HALF_UP)
                : ZERO_MOEDA;

        List<FaturamentoDia> dias = porDia.values().stream()
                .map(AcumuladorDia::paraRecord)
                .toList();

        List<ServicoProcurado> servicosRanking = porServico.values().stream()
                .map(s -> s.paraRecord(total))
                .sorted(Comparator.comparingLong(ServicoProcurado::quantidade).reversed()
                        .thenComparing(ServicoProcurado::faturamentoPrevisto, Comparator.reverseOrder())
                        .thenComparing(ServicoProcurado::servicoNome, String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<ClienteRecorrente> recorrentes = porCliente.values().stream()
                .filter(c -> c.total >= 2)
                .map(AcumuladorCliente::paraRecord)
                .sorted(Comparator.comparingLong(ClienteRecorrente::totalAgendamentos).reversed()
                        .thenComparing(ClienteRecorrente::valorGasto, Comparator.reverseOrder())
                        .thenComparing(ClienteRecorrente::clienteNome, String.CASE_INSENSITIVE_ORDER))
                .toList();

        long clientesUnicos = porCliente.size();
        return new RelatorioPeriodo(
                dataInicio,
                dataFim,
                total,
                agendados,
                concluidos,
                cancelados,
                naoCompareceram,
                faturamentoRealizado,
                faturamentoPrevisto,
                faturamentoARealizar,
                ticketMedio,
                percentual(naoCompareceram, total),
                percentual(cancelados, total),
                percentual(concluidos, total),
                clientesUnicos,
                percentual(recorrentes.size(), clientesUnicos),
                dias,
                servicosRanking,
                recorrentes);
    }

    private static void validarPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio == null || dataFim == null) {
            throw new IllegalArgumentException("Informe as datas inicial e final do período.");
        }
        if (dataInicio.isAfter(dataFim)) {
            throw new IllegalArgumentException("A data inicial deve ser anterior ou igual à data final.");
        }
    }

    private static BigDecimal percentual(long parte, long total) {
        if (total <= 0) {
            return ZERO_PERCENTUAL;
        }
        return BigDecimal.valueOf(parte).multiply(CEM)
                .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }

    private static String formatarDecimal(BigDecimal valor) {
        return String.format(Locale.ROOT, "%s", valor);
    }

    private static String rotuloStatus(StatusAgendamento status) {
        return switch (status) {
            case AGENDADO -> "Agendado";
            case CONCLUIDO -> "Concluido";
            case CANCELADO -> "Cancelado";
            case NAO_COMPARECEU -> "Nao compareceu";
        };
    }

    private static void linhaCsv(StringBuilder csv, String... colunas) {
        for (int i = 0; i < colunas.length; i++) {
            if (i > 0) {
                csv.append(',');
            }
            csv.append(escaparCsv(colunas[i]));
        }
        csv.append("\r\n");
    }

    /**
     * Escapa uma célula CSV segundo RFC 4180 e neutraliza injeção de fórmulas em planilhas.
     *
     * @param valor valor bruto da célula
     * @return célula escapada
     */
    static String escaparCsv(String valor) {
        if (valor == null) {
            return "";
        }
        String seguro = valor;
        if (!seguro.isEmpty()) {
            char primeiro = seguro.charAt(0);
            if (primeiro == '=' || primeiro == '+' || primeiro == '-' || primeiro == '@'
                    || primeiro == '\t' || primeiro == '\r') {
                seguro = "'" + seguro;
            }
        }
        boolean precisaAspas = seguro.indexOf(',') >= 0 || seguro.indexOf('"') >= 0
                || seguro.indexOf('\n') >= 0 || seguro.indexOf('\r') >= 0;
        if (!precisaAspas) {
            return seguro;
        }
        return '"' + seguro.replace("\"", "\"\"") + '"';
    }

    private static final class AcumuladorDia {
        private final LocalDate data;
        private long total;
        private long concluidos;
        private long agendados;
        private BigDecimal realizado = ZERO_MOEDA;
        private BigDecimal previsto = ZERO_MOEDA;

        private AcumuladorDia(LocalDate data) {
            this.data = data;
        }

        private void registrar(StatusAgendamento status, BigDecimal preco) {
            total++;
            if (status == StatusAgendamento.AGENDADO) {
                agendados++;
                previsto = previsto.add(preco);
            } else if (status == StatusAgendamento.CONCLUIDO) {
                concluidos++;
                realizado = realizado.add(preco);
                previsto = previsto.add(preco);
            }
        }

        private FaturamentoDia paraRecord() {
            return new FaturamentoDia(data, total, concluidos, agendados, realizado, previsto);
        }
    }

    private static final class AcumuladorServico {
        private final Long id;
        private final String nome;
        private long quantidade;
        private long concluidos;
        private BigDecimal realizado = ZERO_MOEDA;
        private BigDecimal previsto = ZERO_MOEDA;

        private AcumuladorServico(Long id, String nome) {
            this.id = id;
            this.nome = nome;
        }

        private void registrar(StatusAgendamento status, BigDecimal preco) {
            quantidade++;
            if (status == StatusAgendamento.AGENDADO) {
                previsto = previsto.add(preco);
            } else if (status == StatusAgendamento.CONCLUIDO) {
                concluidos++;
                realizado = realizado.add(preco);
                previsto = previsto.add(preco);
            }
        }

        private ServicoProcurado paraRecord(long totalGeral) {
            return new ServicoProcurado(id, nome, quantidade, concluidos, realizado, previsto,
                    percentual(quantidade, totalGeral));
        }
    }

    private static final class AcumuladorCliente {
        private final Long id;
        private final String nome;
        private final String telefone;
        private long total;
        private long concluidos;
        private long cancelados;
        private long faltas;
        private BigDecimal valorGasto = ZERO_MOEDA;
        private LocalDateTime ultimo;

        private AcumuladorCliente(Long id, String nome, String telefone) {
            this.id = id;
            this.nome = nome;
            this.telefone = telefone;
        }

        private void registrar(StatusAgendamento status, BigDecimal preco, LocalDateTime inicio) {
            total++;
            if (status == StatusAgendamento.CONCLUIDO) {
                concluidos++;
                valorGasto = valorGasto.add(preco);
            } else if (status == StatusAgendamento.CANCELADO) {
                cancelados++;
            } else if (status == StatusAgendamento.NAO_COMPARECEU) {
                faltas++;
            }
            if (ultimo == null || inicio.isAfter(ultimo)) {
                ultimo = inicio;
            }
        }

        private ClienteRecorrente paraRecord() {
            return new ClienteRecorrente(id, nome, telefone, total, concluidos, cancelados, faltas,
                    valorGasto, ultimo);
        }
    }
}

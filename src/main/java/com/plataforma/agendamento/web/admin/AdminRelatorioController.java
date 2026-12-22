package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.ProfissionalService;
import com.plataforma.agendamento.application.relatorio.FaturamentoDia;
import com.plataforma.agendamento.application.relatorio.RelatorioPeriodo;
import com.plataforma.agendamento.application.relatorio.RelatorioService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Tela administrativa de relatórios gerenciais e exportação CSV em {@code /admin/relatorios}.
 */
@Controller
@RequestMapping("/admin/relatorios")
public class AdminRelatorioController {

    private static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final RelatorioService relatorioService;
    private final ProfissionalService profissionalService;
    private final Clock clock;

    /**
     * Cria o controller de relatórios.
     *
     * @param relatorioService serviço de geração de relatórios e CSV
     * @param profissionalService serviço de profissionais (para o filtro opcional)
     * @param clock relógio de referência
     */
    public AdminRelatorioController(RelatorioService relatorioService,
            ProfissionalService profissionalService, Clock clock) {
        this.relatorioService = relatorioService;
        this.profissionalService = profissionalService;
        this.clock = clock;
    }

    /**
     * Renderiza a página de relatórios com filtros de período e profissional.
     *
     * @param dataInicio início opcional do período (padrão: primeiro dia do mês atual)
     * @param dataFim fim opcional do período (padrão: último dia do mês atual)
     * @param profissionalId filtro opcional de profissional
     * @param model modelo da view
     * @return template Thymeleaf de relatórios
     */
    @GetMapping
    public String exibir(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) Long profissionalId,
            Model model) {
        LocalDate hoje = LocalDate.now(clock);
        Periodo periodo = resolverPeriodo(dataInicio, dataFim, hoje);
        if (periodo.inicio().isAfter(periodo.fim())) {
            model.addAttribute("erroFiltro", "A data inicial deve ser anterior ou igual à data final.");
            periodo = mesAtual(hoje);
        }

        RelatorioPeriodo relatorio = relatorioService.gerar(periodo.inicio(), periodo.fim(), profissionalId);
        BigDecimal maxFaturamentoDia = relatorio.faturamentoPorDia().stream()
                .map(FaturamentoDia::faturamentoPrevisto)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ZERO);

        YearMonth mesAtual = YearMonth.from(hoje);
        YearMonth mesAnterior = mesAtual.minusMonths(1);

        model.addAttribute("abaAtiva", "relatorios");
        model.addAttribute("relatorio", relatorio);
        model.addAttribute("maxFaturamentoDia", maxFaturamentoDia);
        model.addAttribute("filtroDataInicio", periodo.inicio());
        model.addAttribute("filtroDataFim", periodo.fim());
        model.addAttribute("filtroProfissionalId", profissionalId);
        model.addAttribute("profissionais", profissionalService.listar());
        model.addAttribute("hoje", hoje);
        model.addAttribute("ultimos7Inicio", hoje.minusDays(6));
        model.addAttribute("ultimos30Inicio", hoje.minusDays(29));
        model.addAttribute("ultimos90Inicio", hoje.minusDays(89));
        model.addAttribute("mesAtualInicio", mesAtual.atDay(1));
        model.addAttribute("mesAtualFim", mesAtual.atEndOfMonth());
        model.addAttribute("mesAnteriorInicio", mesAnterior.atDay(1));
        model.addAttribute("mesAnteriorFim", mesAnterior.atEndOfMonth());
        return "admin/relatorios";
    }

    /**
     * Exporta o relatório consolidado e os agendamentos do período em formato CSV.
     *
     * @param dataInicio início opcional do período
     * @param dataFim fim opcional do período
     * @param profissionalId filtro opcional de profissional
     * @return arquivo CSV para download ou 400 se o período for inválido
     */
    @GetMapping("/exportar.csv")
    public ResponseEntity<byte[]> exportarCsv(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataFim,
            @RequestParam(required = false) Long profissionalId) {
        LocalDate hoje = LocalDate.now(clock);
        Periodo periodo = resolverPeriodo(dataInicio, dataFim, hoje);
        if (periodo.inicio().isAfter(periodo.fim())) {
            return ResponseEntity.badRequest()
                    .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                    .body("A data inicial deve ser anterior ou igual à data final."
                            .getBytes(StandardCharsets.UTF_8));
        }

        String csv = relatorioService.exportarCsv(periodo.inicio(), periodo.fim(), profissionalId);
        String nomeArquivo = "relatorio-agendamentos-" + periodo.inicio() + "-a-" + periodo.fim() + ".csv";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(TEXT_CSV_UTF8);
        headers.setContentDisposition(ContentDisposition.attachment().filename(nomeArquivo).build());
        return ResponseEntity.ok()
                .headers(headers)
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    private static Periodo resolverPeriodo(LocalDate dataInicio, LocalDate dataFim, LocalDate hoje) {
        if (dataInicio == null && dataFim == null) {
            return mesAtual(hoje);
        }
        if (dataInicio != null && dataFim == null) {
            LocalDate fim = dataInicio.isAfter(hoje) ? dataInicio : hoje;
            return new Periodo(dataInicio, fim);
        }
        if (dataInicio == null) {
            return new Periodo(dataFim.withDayOfMonth(1), dataFim);
        }
        return new Periodo(dataInicio, dataFim);
    }

    private static Periodo mesAtual(LocalDate hoje) {
        YearMonth mes = YearMonth.from(hoje);
        return new Periodo(mes.atDay(1), mes.atEndOfMonth());
    }

    private record Periodo(LocalDate inicio, LocalDate fim) {
    }
}

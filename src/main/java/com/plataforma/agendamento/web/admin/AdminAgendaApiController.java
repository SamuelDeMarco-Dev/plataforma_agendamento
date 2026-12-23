package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.agendamento.AgendaService;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint JSON da visão de agenda do painel ({@code GET /api/admin/agenda}).
 */
@RestController
@RequestMapping("/api/admin/agenda")
public class AdminAgendaApiController {

    private final AgendaService agendaService;
    private final EstabelecimentoService estabelecimentoService;
    private final AdminFormatador formatador;
    private final Clock clock;

    /**
     * Cria o controller.
     *
     * @param agendaService serviço da visão de agenda
     * @param estabelecimentoService configurações do estabelecimento
     * @param formatador formatador administrativo
     * @param clock relógio de referência
     */
    public AdminAgendaApiController(AgendaService agendaService, EstabelecimentoService estabelecimentoService,
            AdminFormatador formatador, Clock clock) {
        this.agendaService = agendaService;
        this.estabelecimentoService = estabelecimentoService;
        this.formatador = formatador;
        this.clock = clock;
    }

    /**
     * Retorna agendamentos, bloqueios e expediente do intervalo.
     *
     * @param inicio primeiro dia (inclusivo)
     * @param fim último dia (inclusivo)
     * @param profissional filtro opcional de profissional
     * @return dados da agenda
     */
    @GetMapping
    public AgendaResponse agenda(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim,
            @RequestParam(required = false) Long profissional) {
        return AgendaResponse.de(agendaService.consultar(inicio, fim, profissional), LocalDateTime.now(clock),
                formatador, estabelecimentoService.obter());
    }
}

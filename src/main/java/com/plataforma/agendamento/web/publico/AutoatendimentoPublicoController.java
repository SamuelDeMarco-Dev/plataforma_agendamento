package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.agendamento.AutoatendimentoService;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API pública (sem autenticação) de autoatendimento por token: consulta do resumo, horários livres
 * para remarcação, remarcação e cancelamento pelo cliente.
 */
@RestController
@Tag(name = "Público", description = "Consultas, agendamento e autoatendimento abertos")
@RequestMapping("/api/publico/agendamentos/{token}")
public class AutoatendimentoPublicoController {

    private static final int JANELA_DIAS = 60;

    private final AutoatendimentoService service;

    /**
     * Cria o controller de autoatendimento.
     *
     * @param service casos de uso de autoatendimento
     */
    public AutoatendimentoPublicoController(AutoatendimentoService service) {
        this.service = service;
    }

    /**
     * Retorna o resumo público do agendamento associado ao token.
     *
     * @param token token público
     * @return resumo público e permissão de alteração
     */
    @GetMapping
    @Operation(summary = "Consulta o resumo de um agendamento pelo token público")
    public AutoatendimentoResponse consultar(@PathVariable String token) {
        Agendamento agendamento = service.buscarPorToken(token);
        return AutoatendimentoResponse.de(agendamento, service.avaliarAlteracao(agendamento));
    }

    /**
     * Lista os horários livres para remarcar o agendamento em uma data.
     *
     * @param token token público
     * @param data dia consultado ({@code yyyy-MM-dd})
     * @return horários livres
     */
    @GetMapping("/horarios")
    @Operation(summary = "Horários livres para remarcar o agendamento em uma data")
    public List<HorarioDisponivelResponse> horarios(@PathVariable String token,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return service.listarHorariosParaRemarcacao(token, data).stream()
                .map(HorarioDisponivelResponse::de)
                .toList();
    }

    /**
     * Informa a próxima data com horário livre para remarcação.
     *
     * @param token token público
     * @param data primeiro dia pesquisado ({@code yyyy-MM-dd})
     * @return {@code 200} com a data, ou {@code 204} se não houver vaga nos próximos {@value #JANELA_DIAS} dias
     */
    @GetMapping("/horarios/proximo")
    @Operation(summary = "Próximo dia com horário livre para remarcação")
    public ResponseEntity<ProximaDataResponse> proximo(@PathVariable String token,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return service.proximaDataParaRemarcacao(token, data, JANELA_DIAS)
                .map(d -> ResponseEntity.ok(new ProximaDataResponse(d)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /**
     * Cancela o agendamento respeitando a antecedência mínima configurada.
     *
     * @param token token público
     * @return resumo atualizado
     */
    @PostMapping("/cancelar")
    @Operation(summary = "Cancela o agendamento pelo token público")
    public AutoatendimentoResponse cancelar(@PathVariable String token) {
        Agendamento cancelado = service.cancelarPorToken(token);
        return AutoatendimentoResponse.de(cancelado, service.avaliarAlteracao(cancelado));
    }

    /**
     * Remarca o agendamento para uma nova data e hora, respeitando antecedência mínima e regras.
     *
     * @param token token público
     * @param request nova data e hora de início
     * @return resumo atualizado
     */
    @PostMapping("/remarcar")
    @Operation(summary = "Remarca o agendamento pelo token público")
    public AutoatendimentoResponse remarcar(@PathVariable String token,
            @Valid @RequestBody RemarcarPublicoRequest request) {
        Agendamento remarcado = service.remarcarPorToken(token, request.inicio());
        return AutoatendimentoResponse.de(remarcado, service.avaliarAlteracao(remarcado));
    }
}

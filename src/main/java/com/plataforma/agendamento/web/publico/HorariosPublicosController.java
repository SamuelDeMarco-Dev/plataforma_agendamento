package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.application.disponibilidade.DisponibilidadeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * API pública (sem autenticação) de horários disponíveis.
 */
@RestController
@Tag(name = "Público", description = "Consultas abertas para o link de agendamento")
@RequestMapping("/api/publico/horarios")
public class HorariosPublicosController {

    private static final int JANELA_DIAS = 60;

    private final DisponibilidadeService service;

    /**
     * Cria o controller.
     *
     * @param service cálculo de disponibilidade
     */
    public HorariosPublicosController(DisponibilidadeService service) {
        this.service = service;
    }

    /**
     * Lista os horários livres de um serviço em uma data.
     *
     * @param servico id do serviço
     * @param profissional id do profissional (opcional; sem ele agrega todos que atendem o serviço)
     * @param data dia consultado ({@code yyyy-MM-dd})
     * @return slots livres
     */
    @GetMapping
    @Operation(summary = "Horários livres de um serviço em uma data")
    public List<HorarioDisponivelResponse> listar(@RequestParam Long servico,
            @RequestParam(required = false) Long profissional,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return service.listar(servico, profissional, data).stream().map(HorarioDisponivelResponse::de).toList();
    }

    /**
     * Informa o próximo dia com horário livre a partir de uma data.
     *
     * @param servico id do serviço
     * @param profissional id do profissional (opcional)
     * @param data primeiro dia pesquisado ({@code yyyy-MM-dd})
     * @return {@code 200} com a data, ou {@code 204} se não houver vaga nos próximos {@value #JANELA_DIAS} dias
     */
    @GetMapping("/proximo")
    @Operation(summary = "Próximo dia com horário livre")
    public ResponseEntity<ProximaDataResponse> proximo(@RequestParam Long servico,
            @RequestParam(required = false) Long profissional,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return service.proximaDataComVaga(servico, profissional, data, JANELA_DIAS)
                .map(d -> ResponseEntity.ok(new ProximaDataResponse(d)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}

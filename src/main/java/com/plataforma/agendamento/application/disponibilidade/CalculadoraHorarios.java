package com.plataforma.agendamento.application.disponibilidade;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Cálculo puro dos horários livres de um profissional em um dia.
 */
public final class CalculadoraHorarios {

    private CalculadoraHorarios() {
    }

    /**
     * Gera os inícios livres: dentro de cada faixa de atendimento, em passos fixos a partir do início da faixa,
     * com o serviço terminando dentro da faixa, após {@code agora} e sem sobrepor ocupações.
     *
     * @param data dia consultado
     * @param faixas faixas de atendimento do dia (início e fim como {@link LocalTime} no mesmo dia)
     * @param duracao duração do serviço
     * @param passo intervalo entre inícios candidatos
     * @param ocupados agendamentos ativos e bloqueios que se aplicam ao profissional
     * @param agora instante atual (inícios não posteriores a ele são descartados)
     * @return inícios livres em ordem crescente
     */
    public static List<LocalDateTime> calcular(LocalDate data, List<Intervalo> faixas, Duration duracao,
            Duration passo, List<Intervalo> ocupados, LocalDateTime agora) {
        List<LocalDateTime> livres = new ArrayList<>();
        for (Intervalo faixa : faixas.stream().sorted(Comparator.comparing(Intervalo::inicio)).toList()) {
            for (LocalDateTime candidato = faixa.inicio(); !candidato.plus(duracao).isAfter(faixa.fim());
                    candidato = candidato.plus(passo)) {
                LocalDateTime inicio = candidato;
                LocalDateTime fim = inicio.plus(duracao);
                if (inicio.isAfter(agora) && inicio.toLocalDate().equals(data)
                        && ocupados.stream().noneMatch(o -> o.sobrepoe(inicio, fim))) {
                    livres.add(inicio);
                }
            }
        }
        return livres;
    }
}

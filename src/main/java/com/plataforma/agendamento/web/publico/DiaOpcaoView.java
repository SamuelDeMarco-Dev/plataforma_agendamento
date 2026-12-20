package com.plataforma.agendamento.web.publico;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Opção de data renderizada na barra horizontal de calendário da página {@code /agendar}.
 *
 * @param iso data no formato ISO ({@code yyyy-MM-dd})
 * @param diaSemanaCurto abreviação do dia da semana em português (ex.: {@code Seg})
 * @param diaNumero dia do mês (ex.: {@code 05})
 * @param mesCurto abreviação do mês em português (ex.: {@code Jan})
 * @param hoje indica se representa a data atual
 */
public record DiaOpcaoView(
        String iso,
        String diaSemanaCurto,
        String diaNumero,
        String mesCurto,
        boolean hoje) {

    private static final String[] DIAS_SEMANA = {"Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom"};
    private static final String[] MESES = {
        "Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez"
    };

    /**
     * Gera uma sequência de dias consecutivos a partir de {@code inicio}.
     *
     * @param inicio data inicial (normalmente hoje)
     * @param quantidade número de dias a gerar
     * @return lista ordenada de opções de data
     */
    public static List<DiaOpcaoView> proximosDias(LocalDate inicio, int quantidade) {
        List<DiaOpcaoView> dias = new ArrayList<>(quantidade);
        for (int i = 0; i < quantidade; i++) {
            LocalDate data = inicio.plusDays(i);
            dias.add(new DiaOpcaoView(
                    data.toString(),
                    DIAS_SEMANA[data.getDayOfWeek().getValue() - 1],
                    String.format("%02d", data.getDayOfMonth()),
                    MESES[data.getMonthValue() - 1],
                    i == 0));
        }
        return dias;
    }
}

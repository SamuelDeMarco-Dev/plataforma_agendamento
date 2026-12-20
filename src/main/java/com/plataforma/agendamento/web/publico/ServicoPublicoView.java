package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.domain.Servico;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Representação pública de um serviço ativo exibido na página {@code /agendar}.
 *
 * @param id identificador do serviço
 * @param nome nome do serviço
 * @param descricao descrição opcional
 * @param duracaoMinutos duração em minutos
 * @param duracaoFormatada duração formatada para exibição (ex.: {@code 1h 30min}, {@code 45 min})
 * @param preco valor do serviço
 * @param precoFormatado valor formatado em reais (ex.: {@code R$ 50,00})
 */
public record ServicoPublicoView(
        Long id,
        String nome,
        String descricao,
        int duracaoMinutos,
        String duracaoFormatada,
        BigDecimal preco,
        String precoFormatado) {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    /**
     * Converte a entidade {@link Servico} na visão pública da UI.
     *
     * @param servico serviço ativo
     * @return visão pública formatada
     */
    public static ServicoPublicoView de(Servico servico) {
        return new ServicoPublicoView(
                servico.getId(),
                servico.getNome(),
                servico.getDescricao(),
                servico.getDuracaoMinutos(),
                formatarDuracao(servico.getDuracaoMinutos()),
                servico.getPreco(),
                formatarPreco(servico.getPreco()));
    }

    /**
     * Formata uma duração em minutos de maneira compacta em português.
     *
     * @param minutos duração em minutos
     * @return texto legível (ex.: {@code 45 min}, {@code 1h}, {@code 1h 30min})
     */
    public static String formatarDuracao(int minutos) {
        if (minutos < 60) {
            return minutos + " min";
        }
        int horas = minutos / 60;
        int resto = minutos % 60;
        if (resto == 0) {
            return horas + "h";
        }
        return horas + "h " + resto + "min";
    }

    /**
     * Formata um valor monetário em reais brasileiros ({@code pt-BR}).
     *
     * @param valor preço do serviço
     * @return texto formatado (ex.: {@code R$ 50,00})
     */
    public static String formatarPreco(BigDecimal valor) {
        NumberFormat nf = NumberFormat.getCurrencyInstance(PT_BR);
        return nf.format(valor).replace('\u00A0', ' ');
    }
}

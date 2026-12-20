package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.util.Locale;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

/**
 * Utilitários de formatação e rótulos em português para os templates Thymeleaf do painel admin.
 */
@Component("adminFmt")
public class AdminFormatador {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private static final Map<DayOfWeek, String> DIAS = Map.of(
            DayOfWeek.MONDAY, "Segunda-feira",
            DayOfWeek.TUESDAY, "Terça-feira",
            DayOfWeek.WEDNESDAY, "Quarta-feira",
            DayOfWeek.THURSDAY, "Quinta-feira",
            DayOfWeek.FRIDAY, "Sexta-feira",
            DayOfWeek.SATURDAY, "Sábado",
            DayOfWeek.SUNDAY, "Domingo");

    private static final Map<StatusAgendamento, String> STATUS_ROTULOS = Map.of(
            StatusAgendamento.AGENDADO, "Agendado",
            StatusAgendamento.CONCLUIDO, "Concluído",
            StatusAgendamento.CANCELADO, "Cancelado",
            StatusAgendamento.NAO_COMPARECEU, "Não compareceu");

    private static final Map<StatusAgendamento, String> STATUS_CLASSES = Map.of(
            StatusAgendamento.AGENDADO, "badge-blue",
            StatusAgendamento.CONCLUIDO, "badge-green",
            StatusAgendamento.CANCELADO, "badge-red",
            StatusAgendamento.NAO_COMPARECEU, "badge-amber");

    /**
     * Retorna o nome em português do dia da semana.
     *
     * @param dia dia da semana
     * @return rótulo em português
     */
    public String dia(DayOfWeek dia) {
        return dia == null ? "" : DIAS.getOrDefault(dia, dia.name());
    }

    /**
     * Retorna o rótulo amigável de um status de agendamento.
     *
     * @param status status do agendamento
     * @return rótulo em português
     */
    public String status(StatusAgendamento status) {
        return status == null ? "" : STATUS_ROTULOS.getOrDefault(status, status.name());
    }

    /**
     * Retorna a classe CSS do badge para um status de agendamento.
     *
     * @param status status do agendamento
     * @return classe CSS correspondente
     */
    public String statusClasse(StatusAgendamento status) {
        return status == null ? "badge-neutral" : STATUS_CLASSES.getOrDefault(status, "badge-neutral");
    }

    /**
     * Formata um valor monetário em reais (BRL).
     *
     * @param valor valor monetário
     * @return texto formatado (ex.: {@code R$ 120,00})
     */
    public String moeda(BigDecimal valor) {
        BigDecimal seguro = valor == null ? BigDecimal.ZERO : valor;
        return NumberFormat.getCurrencyInstance(PT_BR).format(seguro);
    }

    /**
     * Calcula o percentual inteiro da receita realizada sobre a prevista (0 a 100).
     *
     * @param realizada receita já realizada
     * @param prevista receita total prevista
     * @return percentual entre 0 e 100
     */
    public int percentualReceita(BigDecimal realizada, BigDecimal prevista) {
        if (realizada == null || prevista == null || prevista.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        int pct = realizada.multiply(BigDecimal.valueOf(100))
                .divide(prevista, 0, RoundingMode.HALF_UP)
                .intValue();
        return Math.max(0, Math.min(100, pct));
    }

    /**
     * Extrai um nome amigável para exibição do usuário autenticado.
     *
     * @param authentication contexto de autenticação atual
     * @return nome completo, e-mail ou {@code "Administrador"}
     */
    public String nomeUsuario(Authentication authentication) {
        if (authentication == null) {
            return "Administrador";
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof OAuth2User oauth) {
            String fullName = oauth.getAttribute("name");
            if (fullName != null && !fullName.isBlank()) {
                return fullName;
            }
            String email = oauth.getAttribute("email");
            if (email != null && !email.isBlank()) {
                return email;
            }
        }
        String nome = authentication.getName();
        return (nome == null || nome.isBlank()) ? "Administrador" : nome;
    }
}

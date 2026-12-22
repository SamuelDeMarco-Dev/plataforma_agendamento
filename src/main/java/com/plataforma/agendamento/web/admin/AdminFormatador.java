package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.application.notificacao.MensagemWhatsApp;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.domain.notificacao.TipoNotificacao;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAccessor;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Utilitários de formatação e rótulos em português para os templates Thymeleaf do painel admin.
 */
@Component("adminFmt")
public class AdminFormatador {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");
    private static final DateTimeFormatter DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy", PT_BR);
    private static final DateTimeFormatter DATA_CURTA_BR = DateTimeFormatter.ofPattern("dd/MM", PT_BR);
    private static final DateTimeFormatter HORA_BR = DateTimeFormatter.ofPattern("HH:mm", PT_BR);
    private static final DateTimeFormatter DATA_HORA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", PT_BR);
    private static final DateTimeFormatter DATA_HORA_CURTA_BR = DateTimeFormatter.ofPattern("dd/MM HH:mm", PT_BR);
    private static final DateTimeFormatter ISO_LOCAL_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private static final Pattern HEX_COR = Pattern.compile("^#[0-9a-fA-F]{6}$");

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
            StatusAgendamento.AGENDADO, "ds-badge-destaque",
            StatusAgendamento.CONCLUIDO, "ds-badge-sucesso",
            StatusAgendamento.CANCELADO, "ds-badge-erro",
            StatusAgendamento.NAO_COMPARECEU, "ds-badge-aviso");

    private final String urlPublica;

    /**
     * Cria o formatador sem URL pública fixa (usa o contexto da requisição HTTP quando disponível).
     */
    public AdminFormatador() {
        this("");
    }

    /**
     * Cria o formatador com URL pública base opcional para links de autoatendimento no WhatsApp.
     *
     * @param urlPublica URL pública configurada (opcional)
     */
    @Autowired
    public AdminFormatador(@Value("${app.url-publica:}") String urlPublica) {
        this.urlPublica = urlPublica == null ? "" : urlPublica.trim();
    }

    /**
     * Monta o link {@code wa.me} a partir de um telefone em qualquer formato, mantendo só dígitos e
     * prefixando o DDI 55 quando ausente.
     *
     * @param telefone telefone informado (ex.: {@code (49) 99931-3662})
     * @return URL do WhatsApp, ou {@code null} se não houver dígitos
     */
    public String whatsappLink(String telefone) {
        if (telefone == null) {
            return null;
        }
        String digitos = telefone.replaceAll("\\D", "");
        if (digitos.isEmpty()) {
            return null;
        }
        boolean comDdi = digitos.startsWith("55") && digitos.length() >= 12;
        return "https://wa.me/" + (comDdi ? digitos : "55" + digitos);
    }

    /**
     * Gera declarações CSS inline sobrescrevendo os tokens de cor de destaque do design system
     * ({@code --cor-destaque}, {@code --cor-destaque-escura} e {@code --cor-destaque-suave}).
     *
     * @param corHex cor hexadecimal no formato {@code #rrggbb}
     * @return string de estilo CSS pronta para {@code th:style}, ou {@code null} se ausente/inválida
     */
    public String estiloCorDestaque(String corHex) {
        if (corHex == null) {
            return null;
        }
        String limpa = corHex.trim();
        if (!HEX_COR.matcher(limpa).matches()) {
            return null;
        }
        String base = limpa.toLowerCase(Locale.ROOT);
        int r = Integer.parseInt(base.substring(1, 3), 16);
        int g = Integer.parseInt(base.substring(3, 5), 16);
        int b = Integer.parseInt(base.substring(5, 7), 16);
        String escura = formatarHex(Math.round(r * 0.80f), Math.round(g * 0.80f), Math.round(b * 0.80f));
        String suave = formatarHex(
                Math.round(r * 0.14f + 255 * 0.86f),
                Math.round(g * 0.14f + 255 * 0.86f),
                Math.round(b * 0.14f + 255 * 0.86f));
        return "--cor-destaque:" + base + ";--cor-destaque-escura:" + escura + ";--cor-destaque-suave:" + suave;
    }

    private static String formatarHex(int r, int g, int b) {
        return String.format(Locale.ROOT, "#%02x%02x%02x",
                Math.max(0, Math.min(255, r)),
                Math.max(0, Math.min(255, g)),
                Math.max(0, Math.min(255, b)));
    }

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
        return status == null ? "ds-badge-neutro" : STATUS_CLASSES.getOrDefault(status, "ds-badge-neutro");
    }

    /**
     * Formata uma data em padrão brasileiro ({@code dd/MM/yyyy}).
     *
     * @param valor data ou data/hora a formatar
     * @return texto formatado ou string vazia se {@code null}
     */
    public String data(TemporalAccessor valor) {
        return valor == null ? "" : DATA_BR.format(valor);
    }

    /**
     * Formata uma data curta em padrão brasileiro ({@code dd/MM}).
     *
     * @param valor data ou data/hora a formatar
     * @return texto formatado ou string vazia se {@code null}
     */
    public String dataCurta(TemporalAccessor valor) {
        return valor == null ? "" : DATA_CURTA_BR.format(valor);
    }

    /**
     * Formata um horário em padrão 24h ({@code HH:mm}).
     *
     * @param valor horário ou data/hora a formatar
     * @return texto formatado ou string vazia se {@code null}
     */
    public String hora(TemporalAccessor valor) {
        return valor == null ? "" : HORA_BR.format(valor);
    }

    /**
     * Formata data e hora em padrão brasileiro ({@code dd/MM/yyyy HH:mm}).
     *
     * @param valor data e hora a formatar
     * @return texto formatado ou string vazia se {@code null}
     */
    public String dataHora(LocalDateTime valor) {
        return valor == null ? "" : DATA_HORA_BR.format(valor);
    }

    /**
     * Formata data curta e hora em padrão brasileiro ({@code dd/MM HH:mm}).
     *
     * @param valor data e hora a formatar
     * @return texto formatado ou string vazia se {@code null}
     */
    public String dataHoraCurta(LocalDateTime valor) {
        return valor == null ? "" : DATA_HORA_CURTA_BR.format(valor);
    }

    /**
     * Formata data e hora no formato ISO aceito por campos {@code datetime-local} ({@code yyyy-MM-dd'T'HH:mm}).
     *
     * @param valor data e hora a formatar
     * @return texto formatado ou string vazia se {@code null}
     */
    public String isoDataHora(LocalDateTime valor) {
        return valor == null ? "" : ISO_LOCAL_MIN.format(valor);
    }

    /**
     * Formata uma contagem com concordância singular/plural em português (ex.: {@code "1 item"}, {@code "2 itens"}).
     *
     * @param quantidade quantidade de elementos
     * @param singular forma no singular (usada quando {@code quantidade == 1})
     * @param plural forma no plural (usada para {@code 0} ou valores diferentes de {@code 1})
     * @return texto com a quantidade e o substantivo flexionado
     */
    public String contagem(long quantidade, String singular, String plural) {
        return quantidade + " " + (quantidade == 1 ? singular : plural);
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
     * Formata um percentual com uma casa decimal em português (ex.: {@code 12,5%}).
     *
     * @param valor percentual (0 a 100)
     * @return texto formatado
     */
    public String percentual(BigDecimal valor) {
        BigDecimal seguro = (valor == null ? BigDecimal.ZERO : valor).setScale(1, RoundingMode.HALF_UP);
        return seguro.toPlainString().replace('.', ',') + "%";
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

    /**
     * Link {@code wa.me} com a mensagem de confirmação ou lembrete pré-preenchida para o cliente.
     *
     * @param agendamento agendamento
     * @param estabelecimento configurações com os modelos de texto
     * @param tipo {@code CONFIRMACAO} ou {@code LEMBRETE}
     * @return URL do WhatsApp, ou {@code null} se o cliente não tem telefone
     */
    public String linkNotificacao(Agendamento agendamento, Estabelecimento estabelecimento, String tipo) {
        TipoNotificacao t = TipoNotificacao.valueOf(tipo);
        return MensagemWhatsApp.link(agendamento.getCliente().getTelefone(),
                MensagemWhatsApp.texto(t, agendamento, estabelecimento, resolverUrlBase()));
    }

    private String resolverUrlBase() {
        if (!urlPublica.isBlank()) {
            return urlPublica;
        }
        try {
            return ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString();
        } catch (IllegalStateException ex) {
            return null;
        }
    }
}

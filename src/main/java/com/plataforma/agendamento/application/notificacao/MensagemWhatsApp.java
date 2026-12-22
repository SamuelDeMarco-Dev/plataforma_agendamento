package com.plataforma.agendamento.application.notificacao;

import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.domain.notificacao.TipoNotificacao;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;

/**
 * Monta textos de WhatsApp a partir de modelos editáveis e gera links {@code wa.me} (provedor gratuito).
 *
 * <p>Variáveis aceitas nos modelos: {@code {cliente}}, {@code {servico}}, {@code {profissional}},
 * {@code {data}}, {@code {hora}}, {@code {estabelecimento}} e {@code {link}} (link de
 * autoatendimento {@code /agendamento/{token}}).</p>
 */
public final class MensagemWhatsApp {

    /** Modelo padrão da confirmação. */
    public static final String MODELO_CONFIRMACAO =
            "Olá, {cliente}! Seu horário de {servico} com {profissional} está confirmado para "
            + "{data} às {hora}. Para consultar, remarcar ou cancelar: {link} — {estabelecimento}";

    /** Modelo padrão do lembrete. */
    public static final String MODELO_LEMBRETE =
            "Olá, {cliente}! Lembrete: amanhã, {data} às {hora}, você tem {servico} com "
            + "{profissional}. Precisa remarcar ou cancelar? {link} — Até lá! {estabelecimento}";

    /** Modelo padrão do aviso ao estabelecimento quando um novo agendamento é criado. */
    public static final String MODELO_AVISO_DONO =
            "Novo agendamento em {estabelecimento}: {cliente} agendou {servico} com "
            + "{profissional} para {data} às {hora}.";

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private MensagemWhatsApp() {
    }

    /**
     * Devolve o modelo configurado do tipo, ou o padrão quando vazio.
     *
     * @param estabelecimento configurações
     * @param tipo tipo da notificação
     * @return modelo de texto
     */
    public static String modelo(Estabelecimento estabelecimento, TipoNotificacao tipo) {
        if (tipo == TipoNotificacao.AVISO_DONO) {
            return MODELO_AVISO_DONO;
        }
        String configurado = tipo == TipoNotificacao.CONFIRMACAO
                ? estabelecimento.getMsgConfirmacao() : estabelecimento.getMsgLembrete();
        if (configurado != null && !configurado.isBlank()) {
            return configurado;
        }
        return tipo == TipoNotificacao.CONFIRMACAO ? MODELO_CONFIRMACAO : MODELO_LEMBRETE;
    }

    /**
     * Monta o link de autoatendimento do agendamento ({@code /agendamento/{token}}), prefixando
     * {@code urlBase} quando informada.
     *
     * @param agendamento agendamento
     * @param urlBase URL pública base (ex.: {@code https://agenda.exemplo.com}), opcional
     * @return URL absoluta ou caminho relativo {@code /agendamento/{token}}
     */
    public static String linkAutoatendimento(Agendamento agendamento, String urlBase) {
        String caminho = "/agendamento/" + agendamento.getTokenPublico();
        if (urlBase == null || urlBase.isBlank()) {
            return caminho;
        }
        String base = urlBase.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + caminho;
    }

    /**
     * Substitui as variáveis do modelo pelos dados do agendamento (link relativo).
     *
     * @param modelo texto com variáveis
     * @param agendamento agendamento
     * @param estabelecimento configurações
     * @return texto final
     */
    public static String renderizar(String modelo, Agendamento agendamento, Estabelecimento estabelecimento) {
        return renderizar(modelo, agendamento, estabelecimento, null);
    }

    /**
     * Substitui as variáveis do modelo pelos dados do agendamento, incluindo {@code {link}}.
     *
     * @param modelo texto com variáveis
     * @param agendamento agendamento
     * @param estabelecimento configurações
     * @param urlBase URL pública base para compor {@code {link}} (opcional)
     * @return texto final
     */
    public static String renderizar(String modelo, Agendamento agendamento, Estabelecimento estabelecimento,
            String urlBase) {
        return modelo
                .replace("{cliente}", agendamento.getCliente().getNome())
                .replace("{servico}", agendamento.getServico().getNome())
                .replace("{profissional}", agendamento.getProfissional().getNome())
                .replace("{data}", DATA.format(agendamento.getInicio()))
                .replace("{hora}", HORA.format(agendamento.getInicio()))
                .replace("{estabelecimento}", estabelecimento.getNome())
                .replace("{link}", linkAutoatendimento(agendamento, urlBase))
                .trim();
    }

    /**
     * Texto pronto do tipo informado (link relativo).
     *
     * @param tipo tipo da notificação
     * @param agendamento agendamento
     * @param estabelecimento configurações
     * @return texto final
     */
    public static String texto(TipoNotificacao tipo, Agendamento agendamento, Estabelecimento estabelecimento) {
        return texto(tipo, agendamento, estabelecimento, null);
    }

    /**
     * Texto pronto do tipo informado com URL pública base opcional para o link de autoatendimento.
     *
     * @param tipo tipo da notificação
     * @param agendamento agendamento
     * @param estabelecimento configurações
     * @param urlBase URL pública base (opcional)
     * @return texto final
     */
    public static String texto(TipoNotificacao tipo, Agendamento agendamento, Estabelecimento estabelecimento,
            String urlBase) {
        return renderizar(modelo(estabelecimento, tipo), agendamento, estabelecimento, urlBase);
    }

    /**
     * Normaliza um telefone brasileiro para dígitos com DDI 55.
     *
     * @param telefone telefone em qualquer formato
     * @return dígitos com DDI, ou {@code null} se não houver dígitos
     */
    public static String telefoneInternacional(String telefone) {
        if (telefone == null) {
            return null;
        }
        String digitos = telefone.replaceAll("\\D", "");
        if (digitos.isEmpty()) {
            return null;
        }
        return digitos.startsWith("55") && digitos.length() >= 12 ? digitos : "55" + digitos;
    }

    /**
     * Gera o link {@code wa.me} com mensagem pré-preenchida.
     *
     * @param telefone telefone do destinatário
     * @param texto mensagem
     * @return URL, ou {@code null} se o telefone for inválido
     */
    public static String link(String telefone, String texto) {
        String numero = telefoneInternacional(telefone);
        if (numero == null) {
            return null;
        }
        return "https://wa.me/" + numero + "?text="
                + URLEncoder.encode(texto, StandardCharsets.UTF_8).replace("+", "%20");
    }
}

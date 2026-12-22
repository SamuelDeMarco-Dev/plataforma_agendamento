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
 * {@code {data}}, {@code {hora}} e {@code {estabelecimento}}.</p>
 */
public final class MensagemWhatsApp {

    /** Modelo padrão da confirmação. */
    public static final String MODELO_CONFIRMACAO =
            "Olá, {cliente}! Seu horário de {servico} com {profissional} está confirmado para "
            + "{data} às {hora}. {estabelecimento}";

    /** Modelo padrão do lembrete. */
    public static final String MODELO_LEMBRETE =
            "Olá, {cliente}! Lembrete: amanhã, {data} às {hora}, você tem {servico} com "
            + "{profissional}. Até lá! {estabelecimento}";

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
        String configurado = tipo == TipoNotificacao.CONFIRMACAO
                ? estabelecimento.getMsgConfirmacao() : estabelecimento.getMsgLembrete();
        if (configurado != null && !configurado.isBlank()) {
            return configurado;
        }
        return tipo == TipoNotificacao.CONFIRMACAO ? MODELO_CONFIRMACAO : MODELO_LEMBRETE;
    }

    /**
     * Substitui as variáveis do modelo pelos dados do agendamento.
     *
     * @param modelo texto com variáveis
     * @param agendamento agendamento
     * @param estabelecimento configurações
     * @return texto final
     */
    public static String renderizar(String modelo, Agendamento agendamento, Estabelecimento estabelecimento) {
        return modelo
                .replace("{cliente}", agendamento.getCliente().getNome())
                .replace("{servico}", agendamento.getServico().getNome())
                .replace("{profissional}", agendamento.getProfissional().getNome())
                .replace("{data}", DATA.format(agendamento.getInicio()))
                .replace("{hora}", HORA.format(agendamento.getInicio()))
                .replace("{estabelecimento}", estabelecimento.getNome())
                .trim();
    }

    /**
     * Texto pronto do tipo informado.
     *
     * @param tipo tipo da notificação
     * @param agendamento agendamento
     * @param estabelecimento configurações
     * @return texto final
     */
    public static String texto(TipoNotificacao tipo, Agendamento agendamento, Estabelecimento estabelecimento) {
        return renderizar(modelo(estabelecimento, tipo), agendamento, estabelecimento);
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

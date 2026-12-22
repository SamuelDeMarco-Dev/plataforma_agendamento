package com.plataforma.agendamento.application.notificacao;

/**
 * Provedor de envio automático de mensagens por WhatsApp.
 */
public interface NotificadorWhatsApp {

    /**
     * Envia uma mensagem de texto.
     *
     * @param telefone telefone do destinatário apenas com dígitos, com DDI (ex.: {@code 5549999313662})
     * @param texto texto da mensagem
     * @return {@code true} se o provedor aceitou a mensagem
     */
    boolean enviar(String telefone, String texto);
}

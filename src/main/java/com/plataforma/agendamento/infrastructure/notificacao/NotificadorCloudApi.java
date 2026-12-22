package com.plataforma.agendamento.infrastructure.notificacao;

import com.plataforma.agendamento.application.notificacao.NotificadorWhatsApp;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Provedor opcional via WhatsApp Cloud API da Meta. Só é criado quando {@code WHATSAPP_TOKEN} e
 * {@code WHATSAPP_PHONE_ID} estão configurados. Mensagens de texto livre só chegam dentro da janela de 24h
 * de conversa iniciada pelo cliente; fora dela a Meta exige modelos aprovados e cobra por conversa.
 */
@Component
@ConditionalOnExpression("!'${app.whatsapp.token:}'.isBlank() and !'${app.whatsapp.phone-id:}'.isBlank()")
public class NotificadorCloudApi implements NotificadorWhatsApp {

    private static final String BASE_PADRAO = "https://graph.facebook.com/v21.0";

    private final RestClient client;
    private final String phoneId;

    /**
     * Cria o provedor com a configuração da aplicação.
     *
     * @param token token de acesso
     * @param phoneId identificador do número de telefone na Cloud API
     * @param baseUrl URL base da Graph API
     */
    @Autowired
    public NotificadorCloudApi(@Value("${app.whatsapp.token}") String token,
            @Value("${app.whatsapp.phone-id}") String phoneId,
            @Value("${app.whatsapp.base-url:" + BASE_PADRAO + "}") String baseUrl) {
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(5));
        fabrica.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().requestFactory(fabrica).baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + token).build();
        this.phoneId = phoneId;
    }

    /**
     * Cria o provedor com um cliente HTTP já configurado (testes).
     *
     * @param client cliente HTTP com URL base e autorização
     * @param phoneId identificador do número de telefone
     */
    public NotificadorCloudApi(RestClient client, String phoneId) {
        this.client = client;
        this.phoneId = phoneId;
    }

    @Override
    public boolean enviar(String telefone, String texto) {
        Map<String, Object> corpo = Map.of(
                "messaging_product", "whatsapp",
                "to", telefone,
                "type", "text",
                "text", Map.of("body", texto));
        try {
            return client.post().uri("/{id}/messages", phoneId).contentType(MediaType.APPLICATION_JSON)
                    .body(corpo).retrieve().toBodilessEntity().getStatusCode().is2xxSuccessful();
        } catch (RestClientException ex) {
            return false;
        }
    }
}

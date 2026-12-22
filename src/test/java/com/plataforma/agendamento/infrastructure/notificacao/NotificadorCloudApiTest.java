package com.plataforma.agendamento.infrastructure.notificacao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class NotificadorCloudApiTest {

    private final RestClient.Builder builder = RestClient.builder()
            .baseUrl("https://graph.test/v1").defaultHeader("Authorization", "Bearer tk");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final NotificadorCloudApi notificador = new NotificadorCloudApi(builder.build(), "123");

    @Test
    void enviaTextoParaACloudApi() {
        server.expect(requestTo("https://graph.test/v1/123/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer tk"))
                .andExpect(jsonPath("$.messaging_product").value("whatsapp"))
                .andExpect(jsonPath("$.to").value("5549999313662"))
                .andExpect(jsonPath("$.text.body").value("oi"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThat(notificador.enviar("5549999313662", "oi")).isTrue();
        server.verify();
    }

    @Test
    void retornaFalsoQuandoAApiFalha() {
        server.expect(requestTo("https://graph.test/v1/123/messages")).andRespond(withServerError());
        assertThat(notificador.enviar("5549999313662", "oi")).isFalse();
    }

    @Test
    void construtorDeProducaoMontaOCliente() {
        assertThat(new NotificadorCloudApi("tk", "123", "https://graph.test/v1")).isNotNull();
    }
}

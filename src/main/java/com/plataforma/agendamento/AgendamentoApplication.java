package com.plataforma.agendamento;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Classe principal da plataforma de agendamento de manicure e pedicure.
 *
 * <p>Responsável por inicializar o contexto do Spring Boot, que realiza a
 * varredura de componentes a partir do pacote {@code com.plataforma.agendamento}.</p>
 */
@SpringBootApplication
public class AgendamentoApplication {

    /**
     * Ponto de entrada da aplicação.
     *
     * <p>Inicia o Spring Boot, criando o contexto da aplicação e subindo o
     * servidor web embarcado.</p>
     *
     * @param args argumentos de linha de comando repassados ao Spring
     */
    public static void main(String[] args) {
        // Inicializa o contexto Spring e o servidor web embarcado.
        SpringApplication.run(AgendamentoApplication.class, args);
    }
}

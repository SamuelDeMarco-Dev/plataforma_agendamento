package com.plataforma.agendamento.web.admin;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Formulário MVC para criação de um novo agendamento pelo administrador.
 */
public class AgendamentoForm {

    @NotNull(message = "Selecione o cliente")
    private Long clienteId;

    @NotNull(message = "Selecione o profissional")
    private Long profissionalId;

    @NotNull(message = "Selecione o serviço")
    private Long servicoId;

    @NotNull(message = "Informe a data e hora de início")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime inicio;

    /**
     * Cria um formulário vazio.
     */
    public AgendamentoForm() {
    }

    /**
     * Retorna o cliente selecionado.
     *
     * @return identificador do cliente
     */
    public Long getClienteId() {
        return clienteId;
    }

    /**
     * Define o cliente selecionado.
     *
     * @param clienteId identificador do cliente
     */
    public void setClienteId(Long clienteId) {
        this.clienteId = clienteId;
    }

    /**
     * Retorna o profissional selecionado.
     *
     * @return identificador do profissional
     */
    public Long getProfissionalId() {
        return profissionalId;
    }

    /**
     * Define o profissional selecionado.
     *
     * @param profissionalId identificador do profissional
     */
    public void setProfissionalId(Long profissionalId) {
        this.profissionalId = profissionalId;
    }

    /**
     * Retorna o serviço selecionado.
     *
     * @return identificador do serviço
     */
    public Long getServicoId() {
        return servicoId;
    }

    /**
     * Define o serviço selecionado.
     *
     * @param servicoId identificador do serviço
     */
    public void setServicoId(Long servicoId) {
        this.servicoId = servicoId;
    }

    /**
     * Retorna a data e hora de início.
     *
     * @return início
     */
    public LocalDateTime getInicio() {
        return inicio;
    }

    /**
     * Define a data e hora de início.
     *
     * @param inicio início
     */
    public void setInicio(LocalDateTime inicio) {
        this.inicio = inicio;
    }
}

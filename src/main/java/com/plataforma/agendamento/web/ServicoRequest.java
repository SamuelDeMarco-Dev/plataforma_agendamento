package com.plataforma.agendamento.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Dados de entrada para criar ou atualizar um serviço.
 *
 * @param nome nome obrigatório (até 100 caracteres)
 * @param descricao descrição opcional (até 500 caracteres)
 * @param duracaoMinutos duração positiva em minutos
 * @param preco preço não negativo
 * @param ativo disponibilidade; padrão {@code true}
 */
public record ServicoRequest(
        @NotBlank @Size(max = 100) String nome,
        @Size(max = 500) String descricao,
        @NotNull @Positive Integer duracaoMinutos,
        @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2) BigDecimal preco,
        Boolean ativo) {

    /**
     * Retorna a disponibilidade efetiva.
     *
     * @return {@code ativo}, ou {@code true} se ausente
     */
    public boolean ativoOuPadrao() {
        return ativo == null || ativo;
    }
}

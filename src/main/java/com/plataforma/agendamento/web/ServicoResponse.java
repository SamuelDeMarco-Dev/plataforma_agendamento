package com.plataforma.agendamento.web;

import com.plataforma.agendamento.domain.Servico;
import java.math.BigDecimal;

/**
 * Representação de um serviço na API.
 *
 * @param id identificador
 * @param nome nome
 * @param descricao descrição
 * @param duracaoMinutos duração em minutos
 * @param preco preço
 * @param ativo disponibilidade
 */
public record ServicoResponse(Long id, String nome, String descricao, Integer duracaoMinutos,
        BigDecimal preco, boolean ativo) {

    /**
     * Converte a entidade em resposta.
     *
     * @param s entidade
     * @return resposta
     */
    public static ServicoResponse de(Servico s) {
        return new ServicoResponse(s.getId(), s.getNome(), s.getDescricao(), s.getDuracaoMinutos(),
                s.getPreco(), s.isAtivo());
    }
}

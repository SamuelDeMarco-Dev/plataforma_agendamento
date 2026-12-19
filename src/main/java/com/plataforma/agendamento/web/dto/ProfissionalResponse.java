package com.plataforma.agendamento.web.dto;

import com.plataforma.agendamento.domain.Profissional;
import java.util.Set;

/**
 * Representação de um profissional na API.
 *
 * @param id identificador
 * @param nome nome
 * @param email e-mail
 * @param ativo se está ativo
 * @param servicoIds identificadores dos serviços atendidos
 */
public record ProfissionalResponse(Long id, String nome, String email, boolean ativo, Set<Long> servicoIds) {

    /**
     * Converte a entidade em resposta.
     *
     * @param p profissional
     * @return resposta
     */
    public static ProfissionalResponse de(Profissional p) {
        return new ProfissionalResponse(p.getId(), p.getNome(), p.getEmail(), p.isAtivo(), p.getServicoIds());
    }
}

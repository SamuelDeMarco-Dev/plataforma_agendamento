package com.plataforma.agendamento.web.publico;

import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Representação pública de um profissional ativo exibido na página {@code /agendar}, sem expor
 * dados privados (e-mail ou telefone).
 *
 * @param id identificador do profissional
 * @param nome nome público do profissional
 * @param inicial primeira letra do nome em maiúscula para o avatar
 * @param servicoIdsCsv identificadores dos serviços atendidos separados por vírgula
 */
public record ProfissionalPublicoView(
        Long id,
        String nome,
        String inicial,
        String servicoIdsCsv) {

    /**
     * Converte um {@link ProfissionalResponse} em visão pública segura.
     *
     * @param profissional resposta interna do profissional
     * @return visão pública sem e-mail nem telefone
     */
    public static ProfissionalPublicoView de(ProfissionalResponse profissional) {
        String nomeLimpo = profissional.nome() != null ? profissional.nome().trim() : "";
        String inicial = nomeLimpo.isEmpty() ? "?" : nomeLimpo.substring(0, 1).toUpperCase();
        String csv = profissional.servicoIds().stream()
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
        return new ProfissionalPublicoView(profissional.id(), nomeLimpo, inicial, csv);
    }

    /**
     * Converte uma lista de respostas filtrando apenas os profissionais ativos, ordenados por nome.
     *
     * @param todos lista completa de profissionais
     * @return profissionais ativos para exibição pública
     */
    public static List<ProfissionalPublicoView> ativos(List<ProfissionalResponse> todos) {
        return todos.stream()
                .filter(ProfissionalResponse::ativo)
                .sorted((a, b) -> a.nome().compareToIgnoreCase(b.nome()))
                .map(ProfissionalPublicoView::de)
                .toList();
    }
}

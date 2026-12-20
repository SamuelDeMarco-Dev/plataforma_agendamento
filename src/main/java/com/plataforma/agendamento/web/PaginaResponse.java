package com.plataforma.agendamento.web;

import java.util.List;
import java.util.function.Function;
import org.springframework.data.domain.Page;

/**
 * Resposta paginada padronizada da API.
 *
 * @param <T> tipo dos itens retornados
 * @param itens itens da página atual
 * @param pagina índice da página (base 0)
 * @param tamanho quantidade máxima de itens por página
 * @param totalElementos total de registros que atendem ao filtro
 * @param totalPaginas total de páginas disponíveis
 */
public record PaginaResponse<T>(List<T> itens, int pagina, int tamanho, long totalElementos, int totalPaginas) {

    /**
     * Constrói uma resposta paginada mapeando cada elemento de uma {@link Page}.
     *
     * @param <E> tipo original da página
     * @param <T> tipo convertido na resposta
     * @param page página retornada pelo repositório
     * @param mapeador função de conversão de cada item
     * @return resposta paginada
     */
    public static <E, T> PaginaResponse<T> de(Page<E> page, Function<E, T> mapeador) {
        return new PaginaResponse<>(page.getContent().stream().map(mapeador).toList(), page.getNumber(),
                page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}

package com.plataforma.agendamento.application;

import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso do CRUD de serviços.
 */
@Service
@Transactional
public class ServicoService {

    private final ServicoRepository repository;

    /**
     * Cria o serviço de aplicação.
     *
     * @param repository repositório de serviços
     */
    public ServicoService(ServicoRepository repository) {
        this.repository = repository;
    }

    /**
     * Lista todos os serviços.
     *
     * @return serviços ordenados por id
     */
    @Transactional(readOnly = true)
    public List<Servico> listar() {
        return repository.findAll(Sort.by("id"));
    }

    /**
     * Busca um serviço pelo id.
     *
     * @param id id do serviço
     * @return serviço encontrado
     * @throws ServicoNaoEncontradoException se não existir
     */
    @Transactional(readOnly = true)
    public Servico buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> new ServicoNaoEncontradoException(id));
    }

    /**
     * Cria um serviço.
     *
     * @param nome nome
     * @param descricao descrição
     * @param duracaoMinutos duração em minutos
     * @param preco preço
     * @param ativo disponibilidade
     * @return serviço salvo
     */
    public Servico criar(String nome, String descricao, Integer duracaoMinutos, BigDecimal preco, boolean ativo) {
        return repository.save(new Servico(nome, descricao, duracaoMinutos, preco, ativo));
    }

    /**
     * Atualiza um serviço existente.
     *
     * @param id id do serviço
     * @param nome nome
     * @param descricao descrição
     * @param duracaoMinutos duração em minutos
     * @param preco preço
     * @param ativo disponibilidade
     * @return serviço atualizado
     * @throws ServicoNaoEncontradoException se não existir
     */
    public Servico atualizar(Long id, String nome, String descricao, Integer duracaoMinutos,
            BigDecimal preco, boolean ativo) {
        Servico servico = buscar(id);
        servico.atualizar(nome, descricao, duracaoMinutos, preco, ativo);
        return repository.save(servico);
    }

    /**
     * Remove um serviço.
     *
     * @param id id do serviço
     * @throws ServicoNaoEncontradoException se não existir
     */
    public void remover(Long id) {
        repository.delete(buscar(id));
    }
}

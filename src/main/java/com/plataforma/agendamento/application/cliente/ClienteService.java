package com.plataforma.agendamento.application.cliente;

import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso do cadastro de clientes.
 */
@Service
@Transactional
public class ClienteService {

    private final ClienteRepository repository;

    /**
     * Cria o serviço.
     *
     * @param repository repositório de clientes
     */
    public ClienteService(ClienteRepository repository) {
        this.repository = repository;
    }

    /**
     * Lista todos os clientes ordenados por nome.
     *
     * @return clientes
     */
    @Transactional(readOnly = true)
    public List<Cliente> listar() {
        return repository.findAll(Sort.by("nome"));
    }

    /**
     * Busca um cliente.
     *
     * @param id id
     * @return o cliente
     * @throws ClienteNaoEncontradoException se não existir
     */
    @Transactional(readOnly = true)
    public Cliente buscar(Long id) {
        return repository.findById(id).orElseThrow(() -> new ClienteNaoEncontradoException(id));
    }

    /**
     * Cadastra um cliente.
     *
     * @param nome nome
     * @param email e-mail opcional
     * @param telefone telefone
     * @return o cliente criado
     * @throws EmailJaCadastradoException se o e-mail informado já existir
     */
    public Cliente criar(String nome, String email, String telefone) {
        String emailNormalizado = normalizar(email);
        if (emailNormalizado != null && repository.existsByEmailIgnoreCase(emailNormalizado)) {
            throw new EmailJaCadastradoException(emailNormalizado);
        }
        return repository.save(new Cliente(nome.trim(), emailNormalizado, telefone.trim()));
    }

    /**
     * Atualiza um cliente.
     *
     * @param id id
     * @param nome nome
     * @param email e-mail opcional
     * @param telefone telefone
     * @return o cliente atualizado
     * @throws ClienteNaoEncontradoException se não existir
     * @throws EmailJaCadastradoException se o e-mail informado pertencer a outro cliente
     */
    public Cliente atualizar(Long id, String nome, String email, String telefone) {
        Cliente cliente = buscar(id);
        String emailNormalizado = normalizar(email);
        if (emailNormalizado != null && repository.existsByEmailIgnoreCaseAndIdNot(emailNormalizado, id)) {
            throw new EmailJaCadastradoException(emailNormalizado);
        }
        cliente.atualizar(nome.trim(), emailNormalizado, telefone.trim());
        return cliente;
    }

    /**
     * Remove um cliente.
     *
     * @param id id
     * @throws ClienteNaoEncontradoException se não existir
     */
    public void remover(Long id) {
        repository.delete(buscar(id));
    }

    private static String normalizar(String email) {
        if (email == null || email.isBlank()) {
            return null;
        }
        return email.trim().toLowerCase(java.util.Locale.ROOT);
    }
}

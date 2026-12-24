package com.plataforma.agendamento.application.cliente;

import com.plataforma.agendamento.application.agendamento.AgendamentoNaoEncontradoException;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vínculo entre a conta Google do cliente e o cadastro {@link Cliente}: identifica pelo subject ou pelo
 * e-mail verificado do Google, nunca pelo WhatsApp digitado (não verificado). Agendamentos feitos sem
 * login só entram na conta com prova de posse do link de autoatendimento.
 * Não toca em {@code usuario}/papéis: o login de cliente nunca concede acesso administrativo.
 */
@Service
@Transactional
public class ClienteContaService {

    /** Expressão regular de WhatsApp no formato E.164 BR. */
    public static final String REGEX_WHATSAPP_E164_BR = "^\\+55[1-9]{2}(?:9\\d{8}|[2-5]\\d{7})$";

    private final ClienteRepository clientes;
    private final AgendamentoRepository agendamentos;

    /**
     * Cria o serviço.
     *
     * @param clientes repositório de clientes
     * @param agendamentos repositório de agendamentos
     */
    public ClienteContaService(ClienteRepository clientes, AgendamentoRepository agendamentos) {
        this.clientes = clientes;
        this.agendamentos = agendamentos;
    }

    /**
     * Localiza o cliente da conta Google, vinculando o subject quando já existe um cadastro (ainda sem
     * conta) com o mesmo e-mail verificado do Google.
     *
     * @param subject subject do Google
     * @param email e-mail verificado
     * @return cliente vinculado, se houver
     */
    public Optional<Cliente> buscarConta(String subject, String email) {
        Optional<Cliente> porSubject = clientes.findByGoogleSubject(subject);
        if (porSubject.isPresent()) {
            return porSubject;
        }
        String normalizado = normalizar(email);
        if (normalizado == null) {
            return Optional.empty();
        }
        Optional<Cliente> porEmail = clientes.findByEmailIgnoreCase(normalizado)
                .filter(c -> c.getGoogleSubject() == null);
        porEmail.ifPresent(c -> c.vincularGoogle(subject));
        return porEmail;
    }

    /**
     * Garante o cadastro de cliente próprio da conta Google. Nunca reaproveita o cadastro de outra
     * pessoa só porque o WhatsApp coincide: o número digitado não é verificado. O cadastro existente
     * só é assumido quando já tem o mesmo e-mail verificado do Google (ver {@link #buscarConta}).
     *
     * @param subject subject do Google
     * @param email e-mail verificado do Google
     * @param nome nome (usado apenas ao criar o cadastro)
     * @param whatsapp WhatsApp E.164 BR (usado apenas ao criar o cadastro)
     * @return cliente da conta
     * @throws IllegalArgumentException se for preciso criar o cadastro e o WhatsApp for inválido
     */
    public Cliente garantirConta(String subject, String email, String nome, String whatsapp) {
        Optional<Cliente> conta = buscarConta(subject, email);
        if (conta.isPresent()) {
            return conta.get();
        }
        if (whatsapp == null || !whatsapp.matches(REGEX_WHATSAPP_E164_BR)) {
            throw new IllegalArgumentException("WhatsApp deve estar no formato E.164 BR (ex.: +5511999990000)");
        }
        String emailNormalizado = normalizar(email);
        String nomeFinal = nome == null || nome.isBlank() ? "Cliente" : nome.trim();
        Cliente novo = new Cliente(nomeFinal.length() > 120 ? nomeFinal.substring(0, 120) : nomeFinal,
                emailLivre(emailNormalizado, null) ? emailNormalizado : null, whatsapp);
        novo.vincularGoogle(subject);
        return clientes.save(novo);
    }

    /**
     * Atualiza nome e WhatsApp do perfil da conta (cria o cadastro próprio se ainda não existir).
     * Não toca em outros cadastros, mesmo que usem o mesmo número.
     *
     * @param subject subject do Google
     * @param email e-mail verificado
     * @param nome novo nome
     * @param whatsapp novo WhatsApp E.164 BR
     * @return cliente atualizado
     * @throws IllegalArgumentException se o WhatsApp for inválido
     */
    public Cliente atualizarPerfil(String subject, String email, String nome, String whatsapp) {
        Cliente cliente = garantirConta(subject, email, nome, whatsapp);
        cliente.atualizar(nome.trim(), cliente.getEmail(), whatsapp);
        return cliente;
    }

    /**
     * Adiciona à conta um agendamento feito sem login, após a prova de posse (abrir o link de
     * autoatendimento do agendamento já logado). Opcionalmente leva junto os demais agendamentos do
     * mesmo cadastro de origem.
     *
     * @param subject subject do Google
     * @param email e-mail verificado
     * @param token token público do agendamento
     * @param incluirDemais se {@code true}, move também os outros agendamentos do mesmo cadastro
     * @return quantidade de agendamentos adicionados à conta
     * @throws PerfilIncompletoException se a conta ainda não tem perfil de cliente
     * @throws AgendamentoNaoEncontradoException se o token não existir
     * @throws AgendamentoDeOutraContaException se o agendamento pertence a outra conta Google
     */
    public int adicionarAgendamentoPorToken(String subject, String email, String token, boolean incluirDemais) {
        Cliente conta = buscarConta(subject, email).orElseThrow(PerfilIncompletoException::new);
        if (token == null || token.isBlank()) {
            throw new AgendamentoNaoEncontradoException("Agendamento não encontrado");
        }
        Agendamento agendamento = agendamentos.findByTokenPublico(token.trim())
                .orElseThrow(() -> new AgendamentoNaoEncontradoException("Agendamento não encontrado"));
        Cliente origem = agendamento.getCliente();
        if (origem.getId().equals(conta.getId())) {
            return 0;
        }
        if (origem.getGoogleSubject() != null) {
            throw new AgendamentoDeOutraContaException();
        }
        List<Agendamento> alvo = incluirDemais
                ? agendamentos.findByClienteIdOrderByInicioDesc(origem.getId()) : List.of(agendamento);
        alvo.forEach(a -> a.transferirPara(conta));
        return alvo.size();
    }

    private boolean emailLivre(String email, Long idAtual) {
        if (email == null) {
            return false;
        }
        return idAtual == null ? !clientes.existsByEmailIgnoreCase(email)
                : !clientes.existsByEmailIgnoreCaseAndIdNot(email, idAtual);
    }

    private static String normalizar(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}

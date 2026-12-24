package com.plataforma.agendamento.application.cliente;

import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import java.util.Locale;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Vínculo entre a conta Google do cliente e o cadastro {@link Cliente}: identifica pelo subject,
 * pelo e-mail ou pelo WhatsApp (clientes que já agendaram sem login) sem duplicar cadastros.
 * Não toca em {@code usuario}/papéis: o login de cliente nunca concede acesso administrativo.
 */
@Service
@Transactional
public class ClienteContaService {

    /** Expressão regular de WhatsApp no formato E.164 BR. */
    public static final String REGEX_WHATSAPP_E164_BR = "^\\+55[1-9]{2}(?:9\\d{8}|[2-5]\\d{7})$";

    private final ClienteRepository clientes;

    /**
     * Cria o serviço.
     *
     * @param clientes repositório de clientes
     */
    public ClienteContaService(ClienteRepository clientes) {
        this.clientes = clientes;
    }

    /**
     * Localiza o cliente da conta Google, vinculando o subject quando o cadastro já existe pelo e-mail.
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
     * Garante o vínculo da conta Google com um cliente usando o WhatsApp: reaproveita o cadastro que
     * já usa o número (sem duplicar), ou o já vinculado à conta (atualizando o número), ou cria um novo.
     *
     * @param subject subject do Google
     * @param email e-mail verificado do Google
     * @param nome nome (usado apenas ao criar o cadastro)
     * @param whatsapp WhatsApp E.164 BR
     * @return cliente vinculado
     * @throws WhatsappEmUsoException se o número pertence a outra conta
     * @throws IllegalArgumentException se o WhatsApp for inválido
     */
    public Cliente vincular(String subject, String email, String nome, String whatsapp) {
        if (whatsapp == null || !whatsapp.matches(REGEX_WHATSAPP_E164_BR)) {
            throw new IllegalArgumentException("WhatsApp deve estar no formato E.164 BR (ex.: +5511999990000)");
        }
        String emailNormalizado = normalizar(email);
        Optional<Cliente> conta = buscarConta(subject, emailNormalizado);
        Optional<Cliente> doNumero = clientes.findFirstByTelefoneOrderByIdAsc(whatsapp);
        if (conta.isPresent()) {
            Cliente cliente = conta.get();
            if (doNumero.isPresent() && !doNumero.get().getId().equals(cliente.getId())) {
                throw new WhatsappEmUsoException();
            }
            cliente.atualizar(cliente.getNome(), cliente.getEmail(), whatsapp);
            return cliente;
        }
        if (doNumero.isPresent()) {
            Cliente cliente = doNumero.get();
            if (cliente.getGoogleSubject() != null && !cliente.getGoogleSubject().equals(subject)) {
                throw new WhatsappEmUsoException();
            }
            cliente.vincularGoogle(subject);
            if (cliente.getEmail() == null && emailLivre(emailNormalizado, cliente.getId())) {
                cliente.atualizar(cliente.getNome(), emailNormalizado, cliente.getTelefone());
            }
            return cliente;
        }
        String nomeFinal = nome == null || nome.isBlank() ? "Cliente" : nome.trim();
        Cliente novo = new Cliente(nomeFinal.length() > 120 ? nomeFinal.substring(0, 120) : nomeFinal,
                emailLivre(emailNormalizado, null) ? emailNormalizado : null, whatsapp);
        novo.vincularGoogle(subject);
        return clientes.save(novo);
    }

    /**
     * Atualiza nome e WhatsApp do perfil do cliente vinculado.
     *
     * @param subject subject do Google
     * @param email e-mail verificado
     * @param nome novo nome
     * @param whatsapp novo WhatsApp E.164 BR
     * @return cliente atualizado
     * @throws WhatsappEmUsoException se o número pertence a outro cadastro
     */
    public Cliente atualizarPerfil(String subject, String email, String nome, String whatsapp) {
        Cliente cliente = vincular(subject, email, nome, whatsapp);
        cliente.atualizar(nome.trim(), cliente.getEmail(), cliente.getTelefone());
        return cliente;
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

package com.plataforma.agendamento.application.auth;

import com.plataforma.agendamento.application.cliente.EmailJaCadastradoException;
import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.domain.usuario.Usuario;
import com.plataforma.agendamento.infrastructure.security.SecurityConfig;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro de usuários, login e emissão de tokens JWT.
 */
@Service
public class AuthService {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Clock clock;
    private final Duration expiracao;

    /**
     * Cria o serviço.
     *
     * @param repository repositório de usuários
     * @param passwordEncoder hash de senhas
     * @param jwtEncoder codificador de JWT
     * @param clock relógio
     * @param expiracaoMinutos validade do token em minutos
     */
    public AuthService(UsuarioRepository repository, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
            Clock clock, @Value("${app.jwt.expiracao-minutos:60}") long expiracaoMinutos) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.clock = clock;
        this.expiracao = Duration.ofMinutes(expiracaoMinutos);
    }

    /**
     * Cadastra um usuário.
     *
     * @param email e-mail (normalizado em minúsculas)
     * @param senha senha em texto puro
     * @param papel papel de acesso
     * @return usuário salvo
     * @throws EmailJaCadastradoException se o e-mail já estiver em uso
     */
    @Transactional
    public Usuario registrar(String email, String senha, Papel papel) {
        String normalizado = normalizar(email);
        if (repository.existsByEmail(normalizado)) {
            throw new EmailJaCadastradoException(normalizado);
        }
        return repository.save(new Usuario(normalizado, passwordEncoder.encode(senha), papel));
    }

    /**
     * Autentica e emite um token.
     *
     * @param email e-mail
     * @param senha senha
     * @return token emitido
     * @throws BadCredentialsException se as credenciais forem inválidas
     */
    @Transactional(readOnly = true)
    public TokenEmitido login(String email, String senha) {
        Usuario usuario = repository.findByEmail(normalizar(email))
                .filter(u -> passwordEncoder.matches(senha, u.getSenhaHash()))
                .orElseThrow(() -> new BadCredentialsException("Credenciais inválidas"));
        return emitir(usuario);
    }

    /**
     * Emite um JWT para o usuário.
     *
     * @param usuario usuário autenticado
     * @return token emitido
     */
    public TokenEmitido emitir(Usuario usuario) {
        Instant agora = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("agendamento")
                .subject(usuario.getEmail())
                .issuedAt(agora)
                .expiresAt(agora.plus(expiracao))
                .claim(SecurityConfig.CLAIM_PAPEL, List.of(usuario.getPapel().name()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenEmitido(token, expiracao.toSeconds(), usuario.getPapel());
    }

    private static String normalizar(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Token emitido.
     *
     * @param token JWT assinado
     * @param expiraEmSegundos validade em segundos
     * @param papel papel do usuário
     */
    public record TokenEmitido(String token, long expiraEmSegundos, Papel papel) {
    }
}

package com.plataforma.agendamento.application.notificacao;

import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.agendamento.Agendamento;
import com.plataforma.agendamento.domain.agendamento.StatusAgendamento;
import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.domain.notificacao.NotificacaoWhatsApp;
import com.plataforma.agendamento.domain.notificacao.TipoNotificacao;
import com.plataforma.agendamento.infrastructure.agendamento.AgendamentoRepository;
import com.plataforma.agendamento.infrastructure.notificacao.NotificacaoWhatsAppRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Envio automático (opcional) de confirmação e lembrete 24h antes, sem reenvio duplicado.
 * Sem provedor configurado, todas as operações são no-op.
 */
@Service
public class NotificacaoWhatsAppService {

    private static final Logger LOG = LoggerFactory.getLogger(NotificacaoWhatsAppService.class);
    private static final Duration ANTECEDENCIA_LEMBRETE = Duration.ofHours(24);

    private final ObjectProvider<NotificadorWhatsApp> notificador;
    private final AgendamentoRepository agendamentos;
    private final NotificacaoWhatsAppRepository registros;
    private final EstabelecimentoService estabelecimentos;
    private final Clock clock;
    private final String urlPublica;

    /**
     * Cria o serviço.
     *
     * @param notificador provedor automático (ausente quando a Cloud API não está configurada)
     * @param agendamentos repositório de agendamentos
     * @param registros registro de envios
     * @param estabelecimentos configurações do estabelecimento
     * @param clock relógio no fuso do estabelecimento
     * @param urlPublica URL pública base para compor o link de autoatendimento (opcional)
     */
    public NotificacaoWhatsAppService(ObjectProvider<NotificadorWhatsApp> notificador,
            AgendamentoRepository agendamentos, NotificacaoWhatsAppRepository registros,
            EstabelecimentoService estabelecimentos, Clock clock,
            @Value("${app.url-publica:}") String urlPublica) {
        this.notificador = notificador;
        this.agendamentos = agendamentos;
        this.registros = registros;
        this.estabelecimentos = estabelecimentos;
        this.clock = clock;
        this.urlPublica = urlPublica;
    }

    /**
     * Indica se o envio automático está ativo.
     *
     * @return {@code true} se há provedor configurado
     */
    public boolean automaticoAtivo() {
        return notificador.getIfAvailable() != null;
    }

    /**
     * Envia a confirmação de um agendamento recém-criado, uma única vez.
     *
     * @param agendamentoId agendamento
     * @return {@code true} se enviou agora
     */
    @Transactional
    public boolean enviarConfirmacao(Long agendamentoId) {
        return agendamentos.findById(agendamentoId)
                .map(a -> enviarPara(a, TipoNotificacao.CONFIRMACAO, a.getCliente().getTelefone(),
                        estabelecimentos.obter()))
                .orElse(false);
    }

    /**
     * Envia aviso de novo agendamento para o WhatsApp do estabelecimento quando o provedor automático
     * estiver ativo e o estabelecimento tiver WhatsApp configurado, uma única vez.
     *
     * @param agendamentoId agendamento recém-criado
     * @return {@code true} se enviou agora
     */
    @Transactional
    public boolean enviarAvisoDono(Long agendamentoId) {
        if (!automaticoAtivo()) {
            return false;
        }
        Estabelecimento estabelecimento = estabelecimentos.obter();
        return agendamentos.findById(agendamentoId)
                .map(a -> enviarPara(a, TipoNotificacao.AVISO_DONO, estabelecimento.getWhatsapp(), estabelecimento))
                .orElse(false);
    }

    /**
     * Envia os lembretes dos agendamentos ativos que começam nas próximas 24h e ainda não receberam.
     *
     * @return quantidade enviada
     */
    @Transactional
    public int enviarLembretes() {
        if (!automaticoAtivo()) {
            return 0;
        }
        LocalDateTime agora = LocalDateTime.now(clock);
        List<Agendamento> proximos = agendamentos.findByStatusAndInicioBetween(
                StatusAgendamento.AGENDADO, agora, agora.plus(ANTECEDENCIA_LEMBRETE));
        Estabelecimento estabelecimento = estabelecimentos.obter();
        int enviados = 0;
        for (Agendamento a : proximos) {
            if (enviarPara(a, TipoNotificacao.LEMBRETE, a.getCliente().getTelefone(), estabelecimento)) {
                enviados++;
            }
        }
        return enviados;
    }

    private boolean enviarPara(Agendamento a, TipoNotificacao tipo, String telefoneBruto,
            Estabelecimento estabelecimento) {
        NotificadorWhatsApp provedor = notificador.getIfAvailable();
        String telefone = MensagemWhatsApp.telefoneInternacional(telefoneBruto);
        if (provedor == null || telefone == null || !a.isAtivo()
                || registros.existsByAgendamentoIdAndTipo(a.getId(), tipo)) {
            return false;
        }
        boolean aceito;
        try {
            aceito = provedor.enviar(telefone, MensagemWhatsApp.texto(tipo, a, estabelecimento, urlPublica));
        } catch (RuntimeException ex) {
            LOG.warn("Falha ao enviar {} do agendamento {}: {}", tipo, a.getId(), ex.getMessage());
            return false;
        }
        if (!aceito) {
            LOG.warn("Provedor recusou {} do agendamento {}", tipo, a.getId());
            return false;
        }
        registros.save(new NotificacaoWhatsApp(a.getId(), tipo, LocalDateTime.now(clock)));
        return true;
    }
}

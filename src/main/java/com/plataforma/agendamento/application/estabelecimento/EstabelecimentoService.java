package com.plataforma.agendamento.application.estabelecimento;

import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import com.plataforma.agendamento.infrastructure.estabelecimento.EstabelecimentoRepository;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leitura e atualização das configurações do estabelecimento.
 */
@Service
public class EstabelecimentoService {

    private final EstabelecimentoRepository repository;

    /**
     * Cria o serviço.
     *
     * @param repository repositório do estabelecimento
     */
    public EstabelecimentoService(EstabelecimentoRepository repository) {
        this.repository = repository;
    }

    /**
     * Obtém as configurações (padrão se o registro ainda não existir).
     *
     * @return estabelecimento
     */
    @Transactional(readOnly = true)
    public Estabelecimento obter() {
        return repository.findById(Estabelecimento.ID_UNICO)
                .orElseGet(() -> new Estabelecimento("Agenda", "America/Sao_Paulo"));
    }

    /**
     * Atualiza as configurações.
     *
     * @param nome nome
     * @param descricao descrição (opcional)
     * @param endereco endereço (opcional)
     * @param whatsapp WhatsApp (opcional)
     * @param logoUrl URL do logo (opcional)
     * @param fusoHorario fuso horário válido
     * @param corDestaque cor de destaque em hexadecimal (opcional)
     * @return estabelecimento salvo
     */
    @Transactional
    public Estabelecimento atualizar(String nome, String descricao, String endereco, String whatsapp,
            String logoUrl, String fusoHorario, String corDestaque) {
        Estabelecimento e = repository.findById(Estabelecimento.ID_UNICO)
                .orElseGet(() -> new Estabelecimento(nome, fusoHorario));
        String corNormalizada = (corDestaque == null || corDestaque.isBlank())
                ? null : corDestaque.trim().toLowerCase(Locale.ROOT);
        e.atualizar(nome, descricao, endereco, whatsapp, logoUrl, fusoHorario, corNormalizada);
        return repository.save(e);
    }

    /**
     * Atualiza os textos das notificações de WhatsApp.
     *
     * @param msgConfirmacao modelo da confirmação (vazio usa o padrão)
     * @param msgLembrete modelo do lembrete (vazio usa o padrão)
     * @return estabelecimento atualizado
     */
    @Transactional
    public Estabelecimento atualizarMensagens(String msgConfirmacao, String msgLembrete) {
        Estabelecimento e = repository.findById(Estabelecimento.ID_UNICO)
                .orElseGet(() -> new Estabelecimento("Agenda", "America/Sao_Paulo"));
        e.atualizarMensagens(msgConfirmacao, msgLembrete);
        return repository.save(e);
    }

    /**
     * Atualiza a antecedência mínima (em horas) para o cliente cancelar ou remarcar pelo link.
     *
     * @param antecedenciaMinimaHoras horas de antecedência ({@code >= 0})
     * @return estabelecimento atualizado
     */
    @Transactional
    public Estabelecimento atualizarAntecedenciaMinima(int antecedenciaMinimaHoras) {
        Estabelecimento e = repository.findById(Estabelecimento.ID_UNICO)
                .orElseGet(() -> new Estabelecimento("Agenda", "America/Sao_Paulo"));
        e.atualizarAntecedenciaMinima(antecedenciaMinimaHoras);
        return repository.save(e);
    }
}

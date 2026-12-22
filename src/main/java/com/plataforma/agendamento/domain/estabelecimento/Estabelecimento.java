package com.plataforma.agendamento.domain.estabelecimento;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Configurações do estabelecimento (registro único, {@code id = 1}).
 */
@Entity
@Table(name = "estabelecimento")
public class Estabelecimento {

    /** Identificador do registro único. */
    public static final long ID_UNICO = 1L;

    /** Antecedência mínima padrão (em horas) para o cliente cancelar ou remarcar. */
    public static final int PADRAO_ANTECEDENCIA_MINIMA_HORAS = 2;

    @Id
    private Long id = ID_UNICO;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(length = 500)
    private String descricao;

    @Column(length = 200)
    private String endereco;

    @Column(length = 20)
    private String whatsapp;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @Column(name = "fuso_horario", nullable = false, length = 60)
    private String fusoHorario;

    @Column(name = "cor_destaque", length = 7)
    private String corDestaque;

    @Column(name = "msg_confirmacao", length = 1000)
    private String msgConfirmacao;

    @Column(name = "msg_lembrete", length = 1000)
    private String msgLembrete;

    @Column(name = "antecedencia_minima_horas", nullable = false)
    private int antecedenciaMinimaHoras = PADRAO_ANTECEDENCIA_MINIMA_HORAS;

    /**
     * Construtor exigido pelo JPA.
     */
    protected Estabelecimento() {
    }

    /**
     * Cria o estabelecimento com valores padrão.
     *
     * @param nome nome de exibição
     * @param fusoHorario identificador do fuso horário
     */
    public Estabelecimento(String nome, String fusoHorario) {
        this.nome = nome;
        this.fusoHorario = fusoHorario;
    }

    /**
     * Atualiza todos os dados editáveis.
     *
     * @param nome nome
     * @param descricao descrição (opcional)
     * @param endereco endereço (opcional)
     * @param whatsapp WhatsApp de contato (opcional)
     * @param logoUrl URL do logo (opcional)
     * @param fusoHorario fuso horário
     * @param corDestaque cor de destaque em hexadecimal (opcional)
     */
    public void atualizar(String nome, String descricao, String endereco, String whatsapp, String logoUrl,
            String fusoHorario, String corDestaque) {
        this.nome = nome;
        this.descricao = descricao;
        this.endereco = endereco;
        this.whatsapp = whatsapp;
        this.logoUrl = logoUrl;
        this.fusoHorario = fusoHorario;
        this.corDestaque = corDestaque;
    }

    /**
     * Atualiza os textos editáveis das notificações de WhatsApp.
     *
     * @param msgConfirmacao modelo da confirmação (opcional)
     * @param msgLembrete modelo do lembrete (opcional)
     */
    public void atualizarMensagens(String msgConfirmacao, String msgLembrete) {
        this.msgConfirmacao = msgConfirmacao;
        this.msgLembrete = msgLembrete;
    }

    /**
     * Atualiza a antecedência mínima (em horas) para o cliente cancelar ou remarcar pelo link.
     *
     * @param antecedenciaMinimaHoras horas de antecedência ({@code >= 0}; {@code 0} desativa o prazo mínimo)
     */
    public void atualizarAntecedenciaMinima(int antecedenciaMinimaHoras) {
        if (antecedenciaMinimaHoras < 0) {
            throw new IllegalArgumentException("A antecedência mínima não pode ser negativa");
        }
        this.antecedenciaMinimaHoras = antecedenciaMinimaHoras;
    }

    /**
     * Antecedência mínima em horas exigida no autoatendimento do cliente.
     *
     * @return horas de antecedência ({@code >= 0})
     */
    public int getAntecedenciaMinimaHoras() {
        return antecedenciaMinimaHoras;
    }

    /**
     * Modelo da mensagem de confirmação.
     *
     * @return modelo ou {@code null} para usar o padrão
     */
    public String getMsgConfirmacao() {
        return msgConfirmacao;
    }

    /**
     * Modelo da mensagem de lembrete.
     *
     * @return modelo ou {@code null} para usar o padrão
     */
    public String getMsgLembrete() {
        return msgLembrete;
    }

    /**
     * Identificador.
     *
     * @return id
     */
    public Long getId() {
        return id;
    }

    /**
     * Nome.
     *
     * @return nome
     */
    public String getNome() {
        return nome;
    }

    /**
     * Descrição.
     *
     * @return descrição ou {@code null}
     */
    public String getDescricao() {
        return descricao;
    }

    /**
     * Endereço.
     *
     * @return endereço ou {@code null}
     */
    public String getEndereco() {
        return endereco;
    }

    /**
     * WhatsApp de contato.
     *
     * @return número ou {@code null}
     */
    public String getWhatsapp() {
        return whatsapp;
    }

    /**
     * URL do logo.
     *
     * @return URL ou {@code null}
     */
    public String getLogoUrl() {
        return logoUrl;
    }

    /**
     * Fuso horário.
     *
     * @return identificador do fuso (ex.: {@code America/Sao_Paulo})
     */
    public String getFusoHorario() {
        return fusoHorario;
    }

    /**
     * Cor de destaque em hexadecimal (ex.: {@code #9a4f3a}).
     *
     * @return cor hexadecimal ou {@code null} para usar o padrão do design system
     */
    public String getCorDestaque() {
        return corDestaque;
    }
}

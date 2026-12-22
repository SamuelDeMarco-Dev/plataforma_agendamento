package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.domain.estabelecimento.Estabelecimento;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DateTimeException;
import java.time.ZoneId;

/**
 * Formulário das configurações do estabelecimento.
 */
public class ConfiguracaoForm {

    @NotBlank(message = "Informe o nome do estabelecimento")
    @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres")
    private String nome;

    @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres")
    private String descricao;

    @Size(max = 200, message = "O endereço deve ter no máximo 200 caracteres")
    private String endereco;

    @Pattern(regexp = "^$|^[0-9+()\\-\\s]{8,20}$", message = "Informe um WhatsApp válido (apenas dígitos, +, () e -)")
    private String whatsapp;

    @Size(max = 500, message = "A URL do logo deve ter no máximo 500 caracteres")
    @Pattern(regexp = "^$|^https?://\\S+$", message = "A URL do logo deve começar com http:// ou https://")
    private String logoUrl;

    @NotBlank(message = "Informe o fuso horário")
    private String fusoHorario = "America/Sao_Paulo";

    @Pattern(regexp = "^$|^#[0-9a-fA-F]{6}$",
            message = "Informe uma cor hexadecimal válida (ex.: #9a4f3a)")
    private String corDestaque;

    @Size(max = 1000, message = "A mensagem deve ter no máximo 1000 caracteres")
    private String msgConfirmacao;

    @Size(max = 1000, message = "A mensagem deve ter no máximo 1000 caracteres")
    private String msgLembrete;

    @NotNull(message = "Informe a antecedência mínima em horas (0 para sem prazo mínimo)")
    @Min(value = 0, message = "A antecedência mínima deve ser maior ou igual a 0 horas")
    @Max(value = 720, message = "A antecedência mínima deve ser de no máximo 720 horas")
    private Integer antecedenciaMinimaHoras = Estabelecimento.PADRAO_ANTECEDENCIA_MINIMA_HORAS;

    /**
     * Cria um formulário com valores padrão.
     */
    public ConfiguracaoForm() {
    }

    /**
     * Preenche o formulário com o estabelecimento atual.
     *
     * @param e estabelecimento
     * @return formulário preenchido
     */
    public static ConfiguracaoForm de(Estabelecimento e) {
        ConfiguracaoForm f = new ConfiguracaoForm();
        f.nome = e.getNome();
        f.descricao = e.getDescricao();
        f.endereco = e.getEndereco();
        f.whatsapp = e.getWhatsapp();
        f.logoUrl = e.getLogoUrl();
        f.fusoHorario = e.getFusoHorario();
        f.corDestaque = e.getCorDestaque();
        f.msgConfirmacao = e.getMsgConfirmacao();
        f.msgLembrete = e.getMsgLembrete();
        f.antecedenciaMinimaHoras = e.getAntecedenciaMinimaHoras();
        return f;
    }

    /**
     * Valida que o fuso horário existe.
     *
     * @return {@code true} se o fuso for reconhecido
     */
    @AssertTrue(message = "Fuso horário desconhecido (ex.: America/Sao_Paulo)")
    public boolean isFusoValido() {
        if (fusoHorario == null || fusoHorario.isBlank()) {
            return true;
        }
        try {
            ZoneId.of(fusoHorario.trim());
            return true;
        } catch (DateTimeException ex) {
            return false;
        }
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
     * Define o nome.
     *
     * @param nome nome
     */
    public void setNome(String nome) {
        this.nome = nome;
    }

    /**
     * Descrição.
     *
     * @return descrição
     */
    public String getDescricao() {
        return descricao;
    }

    /**
     * Define a descrição.
     *
     * @param descricao descrição
     */
    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    /**
     * Endereço.
     *
     * @return endereço
     */
    public String getEndereco() {
        return endereco;
    }

    /**
     * Define o endereço.
     *
     * @param endereco endereço
     */
    public void setEndereco(String endereco) {
        this.endereco = endereco;
    }

    /**
     * WhatsApp.
     *
     * @return WhatsApp
     */
    public String getWhatsapp() {
        return whatsapp;
    }

    /**
     * Define o WhatsApp.
     *
     * @param whatsapp WhatsApp
     */
    public void setWhatsapp(String whatsapp) {
        this.whatsapp = whatsapp;
    }

    /**
     * URL do logo.
     *
     * @return URL
     */
    public String getLogoUrl() {
        return logoUrl;
    }

    /**
     * Define a URL do logo.
     *
     * @param logoUrl URL
     */
    public void setLogoUrl(String logoUrl) {
        this.logoUrl = logoUrl;
    }

    /**
     * Fuso horário.
     *
     * @return fuso
     */
    public String getFusoHorario() {
        return fusoHorario;
    }

    /**
     * Define o fuso horário.
     *
     * @param fusoHorario fuso
     */
    public void setFusoHorario(String fusoHorario) {
        this.fusoHorario = fusoHorario;
    }

    /**
     * Cor de destaque em hexadecimal.
     *
     * @return cor hexadecimal ou {@code null}
     */
    public String getCorDestaque() {
        return corDestaque;
    }

    /**
     * Define a cor de destaque em hexadecimal.
     *
     * @param corDestaque cor hexadecimal (ex.: {@code #9a4f3a})
     */
    public void setCorDestaque(String corDestaque) {
        this.corDestaque = corDestaque;
    }

    /**
     * Modelo da mensagem de confirmação.
     *
     * @return modelo
     */
    public String getMsgConfirmacao() {
        return msgConfirmacao;
    }

    /**
     * Define o modelo da mensagem de confirmação.
     *
     * @param msgConfirmacao modelo
     */
    public void setMsgConfirmacao(String msgConfirmacao) {
        this.msgConfirmacao = msgConfirmacao;
    }

    /**
     * Modelo da mensagem de lembrete.
     *
     * @return modelo
     */
    public String getMsgLembrete() {
        return msgLembrete;
    }

    /**
     * Define o modelo da mensagem de lembrete.
     *
     * @param msgLembrete modelo
     */
    public void setMsgLembrete(String msgLembrete) {
        this.msgLembrete = msgLembrete;
    }

    /**
     * Antecedência mínima (em horas) para o cliente cancelar ou remarcar pelo link.
     *
     * @return horas de antecedência
     */
    public Integer getAntecedenciaMinimaHoras() {
        return antecedenciaMinimaHoras;
    }

    /**
     * Define a antecedência mínima (em horas) para o cliente cancelar ou remarcar pelo link.
     *
     * @param antecedenciaMinimaHoras horas de antecedência
     */
    public void setAntecedenciaMinimaHoras(Integer antecedenciaMinimaHoras) {
        this.antecedenciaMinimaHoras = antecedenciaMinimaHoras;
    }
}

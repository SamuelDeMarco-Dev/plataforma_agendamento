package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.domain.Servico;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Formulário MVC para criação e edição de serviços.
 */
public class ServicoForm {

    @NotBlank(message = "Informe o nome do serviço")
    @Size(max = 100, message = "O nome deve ter no máximo 100 caracteres")
    private String nome;

    @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres")
    private String descricao;

    @NotNull(message = "Informe a duração em minutos")
    @Min(value = 1, message = "A duração deve ser de pelo menos 1 minuto")
    private Integer duracaoMinutos;

    @NotNull(message = "Informe o valor do serviço")
    @DecimalMin(value = "0.00", message = "O valor não pode ser negativo")
    private BigDecimal preco;

    private boolean ativo = true;

    /**
     * Cria um formulário vazio com o serviço marcado como ativo.
     */
    public ServicoForm() {
    }

    /**
     * Preenche um formulário a partir de um serviço existente.
     *
     * @param servico serviço cadastrado
     * @return formulário preenchido
     */
    public static ServicoForm de(Servico servico) {
        ServicoForm form = new ServicoForm();
        form.setNome(servico.getNome());
        form.setDescricao(servico.getDescricao());
        form.setDuracaoMinutos(servico.getDuracaoMinutos());
        form.setPreco(servico.getPreco());
        form.setAtivo(servico.isAtivo());
        return form;
    }

    /**
     * Retorna o nome.
     *
     * @return nome do serviço
     */
    public String getNome() {
        return nome;
    }

    /**
     * Define o nome.
     *
     * @param nome nome do serviço
     */
    public void setNome(String nome) {
        this.nome = nome;
    }

    /**
     * Retorna a descrição.
     *
     * @return descrição opcional
     */
    public String getDescricao() {
        return descricao;
    }

    /**
     * Define a descrição.
     *
     * @param descricao descrição opcional
     */
    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    /**
     * Retorna a duração em minutos.
     *
     * @return duração em minutos
     */
    public Integer getDuracaoMinutos() {
        return duracaoMinutos;
    }

    /**
     * Define a duração em minutos.
     *
     * @param duracaoMinutos duração em minutos
     */
    public void setDuracaoMinutos(Integer duracaoMinutos) {
        this.duracaoMinutos = duracaoMinutos;
    }

    /**
     * Retorna o preço.
     *
     * @return preço do serviço
     */
    public BigDecimal getPreco() {
        return preco;
    }

    /**
     * Define o preço.
     *
     * @param preco preço do serviço
     */
    public void setPreco(BigDecimal preco) {
        this.preco = preco;
    }

    /**
     * Indica se o serviço está ativo.
     *
     * @return {@code true} se ativo
     */
    public boolean isAtivo() {
        return ativo;
    }

    /**
     * Define se o serviço está ativo.
     *
     * @param ativo disponibilidade
     */
    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }
}

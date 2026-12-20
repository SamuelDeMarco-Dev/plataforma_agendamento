package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.web.dto.ProfissionalResponse;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Formulário MVC para criação e edição de profissionais.
 */
public class ProfissionalForm {

    @NotBlank(message = "Informe o nome do profissional")
    @Size(max = 120, message = "O nome deve ter no máximo 120 caracteres")
    private String nome;

    @NotBlank(message = "Informe o e-mail")
    @Email(message = "Informe um e-mail válido")
    @Size(max = 160, message = "O e-mail deve ter no máximo 160 caracteres")
    private String email;

    private boolean ativo = true;

    private Set<Long> servicoIds = new LinkedHashSet<>();

    /**
     * Cria um formulário vazio com o profissional marcado como ativo.
     */
    public ProfissionalForm() {
    }

    /**
     * Preenche um formulário a partir de um profissional existente.
     *
     * @param profissional profissional cadastrado
     * @return formulário preenchido
     */
    public static ProfissionalForm de(ProfissionalResponse profissional) {
        ProfissionalForm form = new ProfissionalForm();
        form.setNome(profissional.nome());
        form.setEmail(profissional.email());
        form.setAtivo(profissional.ativo());
        form.setServicoIds(new LinkedHashSet<>(profissional.servicoIds()));
        return form;
    }

    /**
     * Retorna o nome.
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
     * Retorna o e-mail.
     *
     * @return e-mail
     */
    public String getEmail() {
        return email;
    }

    /**
     * Define o e-mail.
     *
     * @param email e-mail
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /**
     * Indica se está ativo.
     *
     * @return {@code true} se ativo
     */
    public boolean isAtivo() {
        return ativo;
    }

    /**
     * Define se está ativo.
     *
     * @param ativo disponibilidade
     */
    public void setAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    /**
     * Retorna os identificadores de serviços atendidos.
     *
     * @return conjunto de identificadores
     */
    public Set<Long> getServicoIds() {
        return servicoIds;
    }

    /**
     * Define os identificadores de serviços atendidos.
     *
     * @param servicoIds conjunto de identificadores
     */
    public void setServicoIds(Set<Long> servicoIds) {
        this.servicoIds = servicoIds == null ? new LinkedHashSet<>() : new LinkedHashSet<>(servicoIds);
    }
}

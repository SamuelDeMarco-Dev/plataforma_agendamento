package com.plataforma.agendamento.web.admin;

import com.plataforma.agendamento.domain.bloqueio.BloqueioAgenda;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Formulário MVC para criação e edição de bloqueios de agenda.
 */
public class BloqueioForm {

    private Long profissionalId;

    @NotNull(message = "Informe a data e hora de início")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime inicio;

    @NotNull(message = "Informe a data e hora de término")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime fim;

    @NotBlank(message = "Informe o motivo do bloqueio")
    @Size(max = 200, message = "O motivo deve ter no máximo 200 caracteres")
    private String motivo;

    /**
     * Cria um formulário vazio.
     */
    public BloqueioForm() {
    }

    /**
     * Preenche um formulário a partir de um bloqueio existente.
     *
     * @param bloqueio bloqueio cadastrado
     * @return formulário preenchido
     */
    public static BloqueioForm de(BloqueioAgenda bloqueio) {
        BloqueioForm form = new BloqueioForm();
        form.setProfissionalId(bloqueio.getProfissional() == null ? null : bloqueio.getProfissional().getId());
        form.setInicio(bloqueio.getInicio());
        form.setFim(bloqueio.getFim());
        form.setMotivo(bloqueio.getMotivo());
        return form;
    }

    /**
     * Retorna o profissional afetado, ou {@code null} para bloqueio geral.
     *
     * @return identificador do profissional ou {@code null}
     */
    public Long getProfissionalId() {
        return profissionalId;
    }

    /**
     * Define o profissional afetado.
     *
     * @param profissionalId identificador do profissional ou {@code null}
     */
    public void setProfissionalId(Long profissionalId) {
        this.profissionalId = profissionalId;
    }

    /**
     * Retorna o início do bloqueio.
     *
     * @return início
     */
    public LocalDateTime getInicio() {
        return inicio;
    }

    /**
     * Define o início do bloqueio.
     *
     * @param inicio início
     */
    public void setInicio(LocalDateTime inicio) {
        this.inicio = inicio;
    }

    /**
     * Retorna o fim do bloqueio.
     *
     * @return fim
     */
    public LocalDateTime getFim() {
        return fim;
    }

    /**
     * Define o fim do bloqueio.
     *
     * @param fim fim
     */
    public void setFim(LocalDateTime fim) {
        this.fim = fim;
    }

    /**
     * Retorna o motivo do bloqueio.
     *
     * @return motivo
     */
    public String getMotivo() {
        return motivo;
    }

    /**
     * Define o motivo do bloqueio.
     *
     * @param motivo motivo
     */
    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }
}

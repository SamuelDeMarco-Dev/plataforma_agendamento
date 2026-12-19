package com.plataforma.agendamento.application.agendamento;

import static org.assertj.core.api.Assertions.assertThat;

import com.plataforma.agendamento.domain.Pessoa;
import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.cliente.Cliente;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Testes do polimorfismo de {@link Pessoa}.
 */
class PessoaTest {

    @Test
    void clienteEProfissionalSaoPessoasComPapelProprio() {
        Pessoa cliente = new Cliente("Ana", "ana@x.com", "49999990000");
        Pessoa profissional = new Profissional("Beto", "beto@x.com", true, Set.of(1L));

        assertThat(cliente.getPapelDescricao()).isEqualTo("Cliente");
        assertThat(profissional.getPapelDescricao()).isEqualTo("Profissional");
        assertThat(cliente.getTelefone()).isEqualTo("49999990000");
        assertThat(profissional.getTelefone()).isNull();
        assertThat(profissional.getNome()).isEqualTo("Beto");
    }
}

package com.plataforma.agendamento.domain.agendamento;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plataforma.agendamento.domain.Profissional;
import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.domain.cliente.Cliente;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários das transições de status da entidade {@link Agendamento}.
 */
class AgendamentoTest {

    private static final LocalDateTime INICIO = LocalDateTime.of(2099, 1, 5, 9, 0);

    private static Agendamento novoAgendamento() {
        Cliente cliente = new Cliente("Bia", "bia@ex.com", "11999990000");
        Profissional profissional = new Profissional("Ana", "ana@ex.com", true, Set.of(1L));
        Servico servico = new Servico("Manicure", "Mãos", 45, new BigDecimal("40.00"), true);
        return new Agendamento(cliente, profissional, servico, INICIO);
    }

    @Test
    void concluirEMarcarNaoCompareceuPartindoDeAgendado() {
        Agendamento a = novoAgendamento();
        a.concluir();
        assertThat(a.getStatus()).isEqualTo(StatusAgendamento.CONCLUIDO);
        assertThat(a.isAtivo()).isFalse();

        Agendamento b = novoAgendamento();
        b.marcarNaoCompareceu();
        assertThat(b.getStatus()).isEqualTo(StatusAgendamento.NAO_COMPARECEU);
        assertThat(b.isAtivo()).isFalse();
    }

    @Test
    void transicoesApartirDeEstadosFinaisLancamExcecao() {
        Agendamento concluido = novoAgendamento();
        concluido.concluir();
        assertThatThrownBy(concluido::cancelar).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(concluido::concluir).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(concluido::marcarNaoCompareceu).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> concluido.remarcar(INICIO.plusHours(1))).isInstanceOf(IllegalStateException.class);

        Agendamento faltou = novoAgendamento();
        faltou.marcarNaoCompareceu();
        assertThatThrownBy(faltou::cancelar).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(faltou::concluir).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(faltou::marcarNaoCompareceu).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> faltou.remarcar(INICIO.plusHours(1))).isInstanceOf(IllegalStateException.class);
    }
}

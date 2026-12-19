package com.plataforma.agendamento.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.plataforma.agendamento.domain.Servico;
import com.plataforma.agendamento.infrastructure.ServicoRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Testes unitários de {@link ServicoService}.
 */
class ServicoServiceTest {

    private ServicoRepository repository;
    private ServicoService service;

    @BeforeEach
    void setUp() {
        repository = mock(ServicoRepository.class);
        service = new ServicoService(repository);
        when(repository.save(any(Servico.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void criaServico() {
        Servico s = service.criar("Manicure", "Mãos", 45, new BigDecimal("40.00"), true);
        assertThat(s.getNome()).isEqualTo("Manicure");
        assertThat(s.getDuracaoMinutos()).isEqualTo(45);
        assertThat(s.isAtivo()).isTrue();
    }

    @Test
    void atualizaServicoExistente() {
        Servico existente = new Servico("A", null, 30, BigDecimal.TEN, true);
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        Servico s = service.atualizar(1L, "B", "d", 60, BigDecimal.ONE, false);
        assertThat(s.getNome()).isEqualTo("B");
        assertThat(s.getDescricao()).isEqualTo("d");
        assertThat(s.getPreco()).isEqualTo(BigDecimal.ONE);
        assertThat(s.isAtivo()).isFalse();
    }

    @Test
    void buscaInexistenteLancaExcecao() {
        when(repository.findById(9L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.buscar(9L))
                .isInstanceOf(ServicoNaoEncontradoException.class)
                .hasMessageContaining("9");
    }

    @Test
    void removeServicoExistente() {
        Servico existente = new Servico("A", null, 30, BigDecimal.TEN, true);
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        service.remover(1L);
        verify(repository).delete(existente);
    }
}

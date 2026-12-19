package com.plataforma.agendamento;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Testes de inicialização da {@link AgendamentoApplication}.
 */
@SpringBootTest
class AgendamentoApplicationTests {

    /**
     * Verifica se o contexto do Spring sobe sem erros.
     *
     * <p>O teste falha automaticamente caso alguma configuração ou bean
     * impeça a inicialização do contexto.</p>
     */
    @Test
    void contextLoads() {
        // Sem asserções: o sucesso é o próprio carregamento do contexto.
    }
}

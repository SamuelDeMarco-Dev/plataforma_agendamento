package com.plataforma.agendamento.application.cliente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.plataforma.agendamento.domain.cliente.Cliente;
import com.plataforma.agendamento.infrastructure.cliente.ClienteRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** Vínculo da conta Google com o cadastro de cliente (WhatsApp, e-mail e subject). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ClienteContaServiceTest {

    private static final String WHATSAPP = "+5511999990000";

    @Autowired
    private ClienteContaService service;

    @Autowired
    private ClienteRepository clientes;

    @Test
    void primeiroLoginSemCadastroNaoCriaClienteAteInformarWhatsapp() {
        assertThat(service.buscarConta("sub-1", "maria@ex.com")).isEmpty();
        assertThat(clientes.count()).isZero();

        Cliente criado = service.vincular("sub-1", "Maria@Ex.com", "Maria", WHATSAPP);

        assertThat(criado.getGoogleSubject()).isEqualTo("sub-1");
        assertThat(criado.getEmail()).isEqualTo("maria@ex.com");
        assertThat(criado.getTelefone()).isEqualTo(WHATSAPP);
        assertThat(service.buscarConta("sub-1", "maria@ex.com")).contains(criado);
    }

    @Test
    void vinculaAoClienteExistentePeloWhatsappSemDuplicar() {
        Cliente antigo = clientes.save(new Cliente("Maria Antiga", null, WHATSAPP));

        Cliente vinculado = service.vincular("sub-1", "maria@ex.com", "Maria Google", WHATSAPP);

        assertThat(vinculado.getId()).isEqualTo(antigo.getId());
        assertThat(clientes.count()).isEqualTo(1);
        assertThat(vinculado.getGoogleSubject()).isEqualTo("sub-1");
        assertThat(vinculado.getEmail()).isEqualTo("maria@ex.com");
        assertThat(vinculado.getNome()).isEqualTo("Maria Antiga");
    }

    @Test
    void vinculaPeloEmailQuandoCadastroJaTemEmail() {
        Cliente antigo = clientes.save(new Cliente("Maria", "maria@ex.com", WHATSAPP));

        assertThat(service.buscarConta("sub-1", "MARIA@ex.com")).contains(antigo);
        assertThat(antigo.getGoogleSubject()).isEqualTo("sub-1");
    }

    @Test
    void numeroDeOutraContaGoogleEhRecusado() {
        service.vincular("sub-1", "a@ex.com", "A", WHATSAPP);

        assertThatThrownBy(() -> service.vincular("sub-2", "b@ex.com", "B", WHATSAPP))
                .isInstanceOf(WhatsappEmUsoException.class);
        assertThat(clientes.count()).isEqualTo(1);
    }

    @Test
    void contaJaVinculadaTrocaDeWhatsappMasNaoParaNumeroDeOutroCadastro() {
        Cliente conta = service.vincular("sub-1", "a@ex.com", "A", WHATSAPP);
        clientes.save(new Cliente("Outro", null, "+5511988887777"));

        assertThatThrownBy(() -> service.vincular("sub-1", "a@ex.com", "A", "+5511988887777"))
                .isInstanceOf(WhatsappEmUsoException.class);
        Cliente atualizado = service.atualizarPerfil("sub-1", "a@ex.com", "Ana Nova", "+5521977776666");

        assertThat(atualizado.getId()).isEqualTo(conta.getId());
        assertThat(atualizado.getNome()).isEqualTo("Ana Nova");
        assertThat(atualizado.getTelefone()).isEqualTo("+5521977776666");
    }

    @Test
    void whatsappInvalidoEhRecusado() {
        assertThatThrownBy(() -> service.vincular("sub-1", "a@ex.com", "A", "11999990000"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}

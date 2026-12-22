package com.plataforma.agendamento.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import com.plataforma.agendamento.application.auth.AdminInvalidoException;
import com.plataforma.agendamento.application.auth.AuthService;
import com.plataforma.agendamento.application.estabelecimento.EstabelecimentoService;
import com.plataforma.agendamento.domain.usuario.Papel;
import com.plataforma.agendamento.domain.usuario.Usuario;
import com.plataforma.agendamento.infrastructure.usuario.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Dono do estabelecimento: bootstrap, gestão de administradores e configurações.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DonoEstabelecimentoTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AuthService authService;

    @Autowired
    private UsuarioRepository repository;

    @Autowired
    private EstabelecimentoService estabelecimentoService;

    @BeforeEach
    void limpar() {
        repository.deleteAll();
    }

    private static RequestPostProcessor admin(String email) {
        return oauth2Login().attributes(a -> a.put("email", email))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @Test
    void primeiroLoginViraDonoEOutrosViramCliente() {
        Usuario dono = authService.sincronizar("Dono@loja.com", "Dona");
        assertThat(dono.getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(dono.isDono()).isTrue();
        Usuario outro = authService.sincronizar("visita@loja.com", "Visita");
        assertThat(outro.getPapel()).isEqualTo(Papel.CLIENTE);
        assertThat(outro.isDono()).isFalse();
        assertThat(authService.sincronizar("dono@loja.com", "Dona").getPapel()).isEqualTo(Papel.ADMIN);
    }

    @Test
    void adminDaConfiguracaoNaoViraDonoMasEntra() {
        Usuario u = authService.sincronizar("admin@ex.com", "Adm");
        assertThat(u.getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(u.isDono()).isFalse();
        assertThat(authService.fixoPorConfiguracao("ADMIN@ex.com")).isTrue();
    }

    @Test
    void adicionarERemoverAdministrador() {
        authService.sincronizar("dono@loja.com", "Dona");
        Usuario novo = authService.adicionarAdmin(" Novo@Loja.com ");
        assertThat(authService.sincronizar("novo@loja.com", "Novo").getPapel()).isEqualTo(Papel.ADMIN);
        assertThat(authService.listarAdmins()).hasSize(2);
        authService.removerAdmin(novo.getId(), "dono@loja.com");
        assertThat(authService.sincronizar("novo@loja.com", "Novo").getPapel()).isEqualTo(Papel.CLIENTE);
    }

    @Test
    void regrasDeRemocaoEEmailInvalido() {
        Usuario dono = authService.sincronizar("dono@loja.com", "Dona");
        Usuario outro = authService.adicionarAdmin("b@loja.com");
        Usuario fixo = authService.sincronizar("admin@ex.com", "Adm");
        assertThatThrownBy(() -> authService.adicionarAdmin("sem-arroba"))
                .isInstanceOf(AdminInvalidoException.class);
        assertThatThrownBy(() -> authService.removerAdmin(dono.getId(), "b@loja.com"))
                .hasMessageContaining("dono");
        assertThatThrownBy(() -> authService.removerAdmin(outro.getId(), "B@loja.com"))
                .hasMessageContaining("próprio");
        assertThatThrownBy(() -> authService.removerAdmin(fixo.getId(), "dono@loja.com"))
                .hasMessageContaining("ADMIN_EMAILS");
        assertThatThrownBy(() -> authService.removerAdmin(9999L, "dono@loja.com"))
                .hasMessageContaining("não encontrado");
    }

    @Test
    void telaDeConfiguracoesEGestaoDeAdmins() throws Exception {
        authService.sincronizar("dono@loja.com", "Dona");
        mvc.perform(get("/admin/configuracoes").with(admin("dono@loja.com")))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/configuracoes"))
                .andExpect(content().string(containsString("dono@loja.com")));
        mvc.perform(post("/admin/configuracoes/administradores").with(admin("dono@loja.com")).with(csrf())
                        .param("email", "novo@loja.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        mvc.perform(post("/admin/configuracoes/administradores").with(admin("dono@loja.com")).with(csrf())
                        .param("email", "ruim"))
                .andExpect(flash().attributeExists("erro"));
        Long id = repository.findByEmail("novo@loja.com").orElseThrow().getId();
        mvc.perform(post("/admin/configuracoes/administradores/" + id + "/remover")
                        .with(admin("dono@loja.com")).with(csrf()))
                .andExpect(flash().attributeExists("sucesso"));
        mvc.perform(post("/admin/configuracoes/administradores/" + id + "/remover")
                        .with(admin("dono@loja.com")).with(csrf()))
                .andExpect(flash().attributeExists("erro"));
    }

    @Test
    void salvarMensagensWhatsappEditaveis() throws Exception {
        mvc.perform(post("/admin/configuracoes").with(admin("dono@loja.com")).with(csrf())
                        .param("nome", "Studio Bela").param("fusoHorario", "America/Sao_Paulo")
                        .param("msgConfirmacao", "Oi {cliente}!").param("msgLembrete", "")
                        .param("antecedenciaMinimaHoras", "6"))
                .andExpect(status().is3xxRedirection());
        assertThat(estabelecimentoService.obter().getMsgConfirmacao()).isEqualTo("Oi {cliente}!");
        assertThat(estabelecimentoService.obter().getMsgLembrete()).isNull();
        assertThat(estabelecimentoService.obter().getAntecedenciaMinimaHoras()).isEqualTo(6);
        mvc.perform(get("/admin/configuracoes").with(admin("dono@loja.com")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Oi {cliente}!")))
                .andExpect(content().string(containsString("value=\"6\"")));
    }

    @Test
    void salvarConfiguracoesApareceEmAgendar() throws Exception {
        mvc.perform(post("/admin/configuracoes").with(admin("dono@loja.com")).with(csrf())
                        .param("nome", "Studio Bela").param("descricao", "Beleza")
                        .param("endereco", "Rua A, 1").param("whatsapp", "+55 11 99999-0000")
                        .param("logoUrl", "https://x.com/logo.png").param("fusoHorario", "America/Manaus")
                        .param("corDestaque", "#7B3F61"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("sucesso"));
        assertThat(estabelecimentoService.obter().getFusoHorario()).isEqualTo("America/Manaus");
        assertThat(estabelecimentoService.obter().getCorDestaque()).isEqualTo("#7b3f61");
        mvc.perform(get("/agendar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Studio Bela")))
                .andExpect(content().string(containsString("Rua A, 1")))
                .andExpect(content().string(containsString("https://x.com/logo.png")))
                .andExpect(content().string(containsString("https://wa.me/5511999990000")))
                .andExpect(content().string(containsString("--cor-destaque:#7b3f61")));
    }

    @Test
    void configuracoesInvalidasReexibemFormulario() throws Exception {
        mvc.perform(post("/admin/configuracoes").with(admin("dono@loja.com")).with(csrf())
                        .param("nome", "").param("fusoHorario", "Marte/Olimpo")
                        .param("logoUrl", "javascript:alert(1)").param("whatsapp", "abc")
                        .param("corDestaque", "azul").param("antecedenciaMinimaHoras", "-1"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/configuracoes"))
                .andExpect(content().string(containsString("Fuso horário desconhecido")))
                .andExpect(content().string(containsString("http:// ou https://")))
                .andExpect(content().string(containsString("cor hexadecimal")))
                .andExpect(content().string(containsString("maior ou igual a 0")));
    }

    @Test
    void acessoNegadoMostraEmailUsado() throws Exception {
        mvc.perform(get("/admin/configuracoes").with(oauth2Login()
                        .attributes(a -> a.put("email", "intruso@x.com"))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"))))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/acesso-negado"));
        mvc.perform(get("/acesso-negado").with(oauth2Login()
                        .attributes(a -> a.put("email", "Intruso@x.com"))))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("intruso@x.com")));
    }

    @Test
    void acessoNegadoSemEmailUsaMensagemGenerica() throws Exception {
        mvc.perform(get("/acesso-negado"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("não possui papel")));
    }
}

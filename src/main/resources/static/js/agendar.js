(function () {
    "use strict";

    var WHATSAPP_E164_BR = /^\+55[1-9]{2}(?:9\d{8}|[2-5]\d{7})$/;

    var app = document.getElementById("agendar-app");
    if (!app) {
        return;
    }

    var state = {
        servicoId: app.dataset.servicoInicial || "",
        servicoNome: "",
        servicoDuracao: "",
        servicoPreco: "",
        profissionalId: app.dataset.profissionalInicial || "",
        profissionalNome: "Qualquer profissional disponível",
        data: app.dataset.dataInicial || app.dataset.hoje || "",
        slot: null
    };

    var serviceButtons = Array.prototype.slice.call(document.querySelectorAll(".service-card"));
    var profButtons = Array.prototype.slice.call(document.querySelectorAll(".prof-chip"));
    var dayButtons = Array.prototype.slice.call(document.querySelectorAll(".day-pill"));
    var stepChips = Array.prototype.slice.call(document.querySelectorAll(".step-chip"));

    var dataInput = document.getElementById("data-input");
    var profVazio = document.getElementById("profissionais-vazio");
    var horariosContainer = document.getElementById("horarios-container");
    var horariosErro = document.getElementById("horarios-erro");

    var resumoServico = document.getElementById("resumo-servico");
    var resumoProfissional = document.getElementById("resumo-profissional");
    var resumoHorario = document.getElementById("resumo-horario");
    var resumoPreco = document.getElementById("resumo-preco");

    var form = document.getElementById("form-agendamento");
    var inputNome = document.getElementById("input-nome");
    var inputWhatsapp = document.getElementById("input-whatsapp");
    var erroNome = document.getElementById("erro-nome");
    var erroWhatsapp = document.getElementById("erro-whatsapp");
    var formErro = document.getElementById("form-erro");
    var btnConfirmar = document.getElementById("btn-confirmar");
    var btnConfirmarTexto = document.getElementById("btn-confirmar-texto");
    var dicaConfirmar = document.getElementById("dica-confirmar");

    var fluxoSection = document.getElementById("fluxo-agendamento");
    var confirmacaoWidget = document.getElementById("confirmacao-widget");
    var confAutoatendimentoBox = document.getElementById("conf-autoatendimento-box");
    var confLinkAutoatendimento = document.getElementById("conf-link-autoatendimento");
    var confLinkCopiado = document.getElementById("conf-link-copiado");
    var btnCopiarLink = document.getElementById("btn-copiar-link");
    var btnGerenciarAgendamento = document.getElementById("btn-gerenciar-agendamento");
    var btnConfirmacaoWhatsapp = document.getElementById("btn-confirmacao-whatsapp");
    var btnConfirmacaoWhatsappTexto = document.getElementById("btn-confirmacao-whatsapp-texto");
    var btnNovo = document.getElementById("btn-novo-agendamento");

    var diasStrip = document.getElementById("dias-strip");
    var btnDiasAnterior = document.getElementById("btn-dias-anterior");
    var btnDiasProximo = document.getElementById("btn-dias-proximo");

    var estabelecimentoNome = app.dataset.estabelecimentoNome || "";
    var estabelecimentoWhatsappUrl = app.dataset.estabelecimentoWhatsappUrl || "";

    // Cliente logado com Google: nome e WhatsApp já vêm do perfil.
    if (app.dataset.clienteNome) {
        inputNome.value = app.dataset.clienteNome;
    }
    if (app.dataset.clienteWhatsapp) {
        inputWhatsapp.value = mascararWhatsappNacional(app.dataset.clienteWhatsapp);
    }

    var activeFetch = null;
    var submitting = false;

    function formatarDataBr(isoDate) {
        if (!isoDate || isoDate.length < 10) {
            return isoDate || "—";
        }
        var partes = isoDate.slice(0, 10).split("-");
        if (partes.length !== 3) {
            return isoDate;
        }
        return partes[2] + "/" + partes[1] + "/" + partes[0];
    }

    function extrairHora(isoDateTime) {
        if (!isoDateTime || isoDateTime.length < 16) {
            return "";
        }
        return isoDateTime.slice(11, 16);
    }

    function normalizarWhatsappE164(raw) {
        var digits = (raw || "").replace(/\D/g, "");
        if (digits.length === 12 || digits.length === 13) {
            if (digits.indexOf("55") === 0) {
                return "+" + digits;
            }
        }
        if (digits.length === 10 || digits.length === 11) {
            return "+55" + digits;
        }
        return "";
    }

    function mascararWhatsappNacional(raw) {
        var digits = (raw || "").replace(/\D/g, "");
        if ((digits.length === 12 || digits.length === 13) && digits.indexOf("55") === 0) {
            digits = digits.slice(2);
        }
        digits = digits.slice(0, 11);
        if (digits.length <= 2) {
            return digits;
        }
        if (digits.length <= 6) {
            return "(" + digits.slice(0, 2) + ") " + digits.slice(2);
        }
        if (digits.length <= 10) {
            return "(" + digits.slice(0, 2) + ") " + digits.slice(2, 6) + "-" + digits.slice(6);
        }
        return "(" + digits.slice(0, 2) + ") " + digits.slice(2, 7) + "-" + digits.slice(7);
    }

    function formatarWhatsappExibicao(e164) {
        var nacional = mascararWhatsappNacional(e164);
        return nacional ? "+55 " + nacional : e164;
    }

    function limparErrosFormulario() {
        erroNome.hidden = true;
        erroNome.textContent = "";
        inputNome.classList.remove("is-invalid");
        inputNome.removeAttribute("aria-invalid");

        erroWhatsapp.hidden = true;
        erroWhatsapp.textContent = "";
        inputWhatsapp.classList.remove("is-invalid");
        inputWhatsapp.removeAttribute("aria-invalid");

        formErro.hidden = true;
        formErro.textContent = "";
    }

    function mostrarErroCampo(input, el, msg) {
        input.classList.add("is-invalid");
        input.setAttribute("aria-invalid", "true");
        el.textContent = msg;
        el.hidden = false;
    }

    function focarPrimeiroCampoInvalido() {
        var primeiro = form && form.querySelector(".is-invalid, [aria-invalid='true']");
        if (primeiro) {
            if (primeiro.scrollIntoView) {
                primeiro.scrollIntoView({ behavior: "smooth", block: "center" });
            }
            if (primeiro.focus) {
                primeiro.focus();
            }
        }
    }

    function atualizarEtapas() {
        if (confirmacaoWidget && !confirmacaoWidget.hidden) {
            stepChips.forEach(function (chip) {
                chip.classList.remove("is-active");
                chip.classList.add("is-done");
            });
            return;
        }
        var passoAtual = 1;
        if (state.servicoId) {
            passoAtual = 3;
        }
        if (state.slot) {
            passoAtual = 4;
        }
        stepChips.forEach(function (chip) {
            var num = Number(chip.dataset.step);
            chip.classList.remove("is-active", "is-done");
            if (num < passoAtual) {
                chip.classList.add("is-done");
            } else if (num === passoAtual) {
                chip.classList.add("is-active");
            }
        });
    }

    function atualizarResumo() {
        resumoServico.textContent = state.servicoId
            ? state.servicoNome + " (" + state.servicoDuracao + ")"
            : "Escolha um serviço";

        if (state.slot) {
            resumoProfissional.textContent = state.slot.profissionalNome;
            resumoHorario.textContent = formatarDataBr(state.slot.inicio) + " às "
                + extrairHora(state.slot.inicio) + "–" + extrairHora(state.slot.fim);
        } else {
            resumoProfissional.textContent = state.profissionalId
                ? state.profissionalNome
                : "Qualquer profissional";
            resumoHorario.textContent = state.servicoId
                ? "Escolha um horário em " + formatarDataBr(state.data)
                : "Escolha um horário";
        }

        resumoPreco.textContent = state.servicoId ? state.servicoPreco : "—";
        btnConfirmar.disabled = submitting || !state.servicoId || !state.slot;
        if (dicaConfirmar) {
            dicaConfirmar.hidden = !btnConfirmar.disabled || submitting;
            dicaConfirmar.textContent = !state.servicoId
                ? "Escolha um serviço para continuar."
                : "Escolha um horário disponível para liberar a confirmação.";
        }
        atualizarEtapas();
    }

    function filtrarProfissionaisPorServico() {
        var visiveis = 0;
        var selecionadoAindaVisivel = !state.profissionalId;

        profButtons.forEach(function (btn) {
            var id = btn.dataset.profissionalId || "";
            if (!id) {
                btn.hidden = false;
                return;
            }
            var servicos = (btn.dataset.servicos || "").split(",").filter(Boolean);
            var atende = !state.servicoId || servicos.indexOf(String(state.servicoId)) !== -1;
            btn.hidden = !atende;
            if (atende) {
                visiveis++;
                if (id === String(state.profissionalId)) {
                    selecionadoAindaVisivel = true;
                }
            }
        });

        if (!selecionadoAindaVisivel) {
            selecionarProfissional("", "Qualquer profissional disponível", false);
        }

        profVazio.hidden = !(state.servicoId && visiveis === 0);
    }

    function selecionarProfissional(id, nome, recarregar) {
        state.profissionalId = id || "";
        state.profissionalNome = nome || "Qualquer profissional disponível";
        state.slot = null;

        profButtons.forEach(function (btn) {
            var ativo = (btn.dataset.profissionalId || "") === state.profissionalId;
            btn.classList.toggle("is-selected", ativo);
            btn.setAttribute("aria-pressed", String(ativo));
        });

        atualizarResumo();
        if (recarregar && state.servicoId) {
            carregarHorarios();
        }
    }

    function selecionarServico(btn, recarregar) {
        state.servicoId = btn.dataset.servicoId || "";
        state.servicoNome = btn.dataset.servicoNome || "";
        state.servicoDuracao = btn.dataset.servicoDuracao || "";
        state.servicoPreco = btn.dataset.servicoPreco || "";
        state.slot = null;

        serviceButtons.forEach(function (item) {
            var ativo = item === btn;
            item.classList.toggle("is-selected", ativo);
            item.setAttribute("aria-pressed", String(ativo));
        });

        filtrarProfissionaisPorServico();
        atualizarResumo();
        if (recarregar) {
            carregarHorarios();
        }
    }

    function selecionarData(isoDate, recarregar) {
        if (!isoDate) {
            return;
        }
        state.data = isoDate;
        state.slot = null;
        if (dataInput && dataInput.value !== isoDate) {
            dataInput.value = isoDate;
        }
        dayButtons.forEach(function (btn) {
            var ativo = btn.dataset.dia === isoDate;
            btn.classList.toggle("is-selected", ativo);
            btn.setAttribute("aria-pressed", String(ativo));
            if (ativo && btn.scrollIntoView) {
                btn.scrollIntoView({ behavior: "smooth", inline: "nearest", block: "nearest" });
            }
        });
        atualizarResumo();
        if (recarregar && state.servicoId) {
            carregarHorarios();
        }
    }

    function renderSkeleton() {
        horariosErro.hidden = true;
        horariosContainer.innerHTML =
            '<div class="slots-skeleton" aria-label="Carregando horários">'
            + '<div class="skeleton-pill"></div>'.repeat(6)
            + '</div>';
    }

    function renderVazio(titulo, texto) {
        horariosContainer.innerHTML = "";
        var box = document.createElement("div");
        box.className = "empty-state empty-state-compact";

        var pTitle = document.createElement("p");
        pTitle.className = "empty-title";
        pTitle.textContent = titulo;

        var pText = document.createElement("p");
        pText.className = "empty-text";
        pText.textContent = texto;

        box.appendChild(pTitle);
        box.appendChild(pText);
        horariosContainer.appendChild(box);
    }

    function formatarDataCurta(iso) {
        var p = iso.split("-");
        return p[2] + "/" + p[1];
    }

    function sugerirProximoDia() {
        var params = new URLSearchParams({ servico: state.servicoId, data: state.data });
        if (state.profissionalId) {
            params.set("profissional", state.profissionalId);
        }
        var servicoConsulta = state.servicoId;
        var dataConsulta = state.data;
        fetch("/api/publico/horarios/proximo?" + params.toString(), { headers: { "Accept": "application/json" } })
            .then(function (resp) {
                return resp.status === 200 ? resp.json() : null;
            })
            .then(function (body) {
                if (state.servicoId !== servicoConsulta || state.data !== dataConsulta) {
                    return;
                }
                var box = horariosContainer.querySelector(".empty-state");
                if (!box) {
                    return;
                }
                var texto = document.createElement("p");
                texto.className = "empty-text";
                if (body && body.data) {
                    var btn = document.createElement("button");
                    btn.type = "button";
                    btn.className = "ds-btn ds-btn-secundario btn-sm";
                    btn.textContent = "Ver " + formatarDataCurta(body.data);
                    btn.addEventListener("click", function () {
                        selecionarData(body.data, true);
                    });
                    texto.textContent = "Próximo dia com vaga: " + formatarDataCurta(body.data) + ". ";
                    texto.appendChild(btn);
                } else {
                    texto.textContent = "Não há vagas nos próximos 60 dias. Entre em contato pelo WhatsApp do estabelecimento.";
                }
                box.appendChild(texto);
            })
            .catch(function () { /* sugestão é opcional */ });
    }

    function renderHorarios(lista) {
        if (!lista || lista.length === 0) {
            renderVazio(
                "Nenhum horário livre neste dia",
                "Experimente escolher outra data ou deixar o profissional como \"Qualquer profissional\"."
            );
            sugerirProximoDia();
            return;
        }

        horariosContainer.innerHTML = "";
        var grid = document.createElement("div");
        grid.className = "slots-grid";
        grid.setAttribute("role", "radiogroup");
        grid.setAttribute("aria-label", "Horários disponíveis");

        lista.forEach(function (item) {
            var btn = document.createElement("button");
            btn.type = "button";
            btn.className = "slot-tile";
            btn.dataset.inicio = item.inicio;
            btn.dataset.fim = item.fim;
            btn.dataset.profissionalId = String(item.profissionalId);
            btn.dataset.profissionalNome = item.profissionalNome;
            btn.setAttribute("aria-pressed", "false");

            var timeSpan = document.createElement("span");
            timeSpan.className = "slot-time";
            timeSpan.textContent = extrairHora(item.inicio);
            btn.appendChild(timeSpan);

            if (!state.profissionalId) {
                var profSpan = document.createElement("span");
                profSpan.className = "slot-prof";
                profSpan.textContent = item.profissionalNome;
                btn.appendChild(profSpan);
            }

            btn.addEventListener("click", function () {
                selecionarSlot(btn);
            });

            grid.appendChild(btn);
        });

        horariosContainer.appendChild(grid);
    }

    function selecionarSlot(btn) {
        state.slot = {
            inicio: btn.dataset.inicio,
            fim: btn.dataset.fim,
            profissionalId: Number(btn.dataset.profissionalId),
            profissionalNome: btn.dataset.profissionalNome
        };

        var tiles = horariosContainer.querySelectorAll(".slot-tile");
        Array.prototype.forEach.call(tiles, function (tile) {
            var ativo = tile === btn;
            tile.classList.toggle("is-selected", ativo);
            tile.setAttribute("aria-pressed", String(ativo));
        });

        limparErrosFormulario();
        atualizarResumo();
    }

    function carregarHorarios() {
        if (!state.servicoId || !state.data) {
            renderVazio(
                "Selecione um serviço acima",
                "Assim que você escolher o serviço, mostraremos os horários livres."
            );
            return;
        }

        if (activeFetch && typeof activeFetch.abort === "function") {
            activeFetch.abort();
        }
        activeFetch = typeof AbortController !== "undefined" ? new AbortController() : null;

        renderSkeleton();

        var params = new URLSearchParams({
            servico: state.servicoId,
            data: state.data
        });
        if (state.profissionalId) {
            params.set("profissional", state.profissionalId);
        }

        fetch("/api/publico/horarios?" + params.toString(), {
            headers: { "Accept": "application/json" },
            signal: activeFetch ? activeFetch.signal : undefined
        })
            .then(function (resp) {
                return resp.json().catch(function () { return null; }).then(function (body) {
                    if (!resp.ok) {
                        var msg = (body && body.mensagem)
                            ? body.mensagem
                            : "Não foi possível carregar os horários.";
                        throw new Error(msg);
                    }
                    return body;
                });
            })
            .then(function (lista) {
                horariosErro.hidden = true;
                renderHorarios(lista);
            })
            .catch(function (err) {
                if (err && err.name === "AbortError") {
                    return;
                }
                horariosErro.textContent = (err && err.message)
                    ? err.message
                    : "Erro de conexão ao buscar horários.";
                horariosErro.hidden = false;
                renderVazio("Não foi possível consultar horários", "Verifique sua seleção e tente novamente.");
            });
    }

    function exibirConfirmacao(dados) {
        document.getElementById("conf-codigo").textContent = "#" + dados.id;
        document.getElementById("conf-servico").textContent = dados.servicoNome;
        document.getElementById("conf-profissional").textContent = dados.profissionalNome;
        document.getElementById("conf-data").textContent = formatarDataBr(dados.inicio);
        document.getElementById("conf-horario").textContent =
            extrairHora(dados.inicio) + " – " + extrairHora(dados.fim);
        document.getElementById("conf-cliente").textContent = dados.clienteNome;
        document.getElementById("conf-whatsapp").textContent = formatarWhatsappExibicao(dados.whatsapp);

        var linkAutoatendimento = dados.tokenPublico
            ? window.location.origin + "/agendamento/" + dados.tokenPublico
            : "";

        if (confAutoatendimentoBox && confLinkAutoatendimento) {
            if (linkAutoatendimento) {
                confLinkAutoatendimento.href = "/agendamento/" + dados.tokenPublico;
                confLinkAutoatendimento.textContent = linkAutoatendimento;
                confAutoatendimentoBox.hidden = false;
                if (confLinkCopiado) {
                    confLinkCopiado.hidden = true;
                }
            } else {
                confAutoatendimentoBox.hidden = true;
            }
        }
        if (btnGerenciarAgendamento) {
            if (linkAutoatendimento) {
                btnGerenciarAgendamento.href = "/agendamento/" + dados.tokenPublico;
                btnGerenciarAgendamento.hidden = false;
            } else {
                btnGerenciarAgendamento.hidden = true;
            }
        }

        if (btnConfirmacaoWhatsapp) {
            var textoResumo = "Olá! Agendamento confirmado (#" + dados.id + ")"
                + (estabelecimentoNome ? " — " + estabelecimentoNome : "")
                + "\nServiço: " + dados.servicoNome
                + "\nProfissional: " + dados.profissionalNome
                + "\nData: " + formatarDataBr(dados.inicio)
                + " às " + extrairHora(dados.inicio) + "–" + extrairHora(dados.fim)
                + "\nCliente: " + dados.clienteNome
                + (linkAutoatendimento ? "\nGerenciar agendamento: " + linkAutoatendimento : "");
            var baseWa = estabelecimentoWhatsappUrl || "https://wa.me/";
            btnConfirmacaoWhatsapp.href = baseWa + "?text=" + encodeURIComponent(textoResumo);
            if (btnConfirmacaoWhatsappTexto) {
                btnConfirmacaoWhatsappTexto.textContent = estabelecimentoWhatsappUrl
                    ? "Falar no WhatsApp"
                    : "Enviar resumo no WhatsApp";
            }
        }

        stepChips.forEach(function (chip) {
            chip.classList.remove("is-active");
            chip.classList.add("is-done");
        });

        fluxoSection.hidden = true;
        confirmacaoWidget.hidden = false;
        window.scrollTo({ top: 0, behavior: "smooth" });
    }

    function submeterAgendamento(event) {
        event.preventDefault();
        limparErrosFormulario();

        if (!state.servicoId || !state.slot) {
            formErro.textContent = "Escolha o serviço e o horário antes de confirmar.";
            formErro.hidden = false;
            return;
        }

        var nome = (inputNome.value || "").trim();
        var whatsappE164 = normalizarWhatsappE164(inputWhatsapp.value);
        var valido = true;

        if (!nome) {
            mostrarErroCampo(inputNome, erroNome, "Informe seu nome.");
            valido = false;
        } else if (nome.length > 120) {
            mostrarErroCampo(inputNome, erroNome, "O nome pode ter no máximo 120 caracteres.");
            valido = false;
        }

        if (!WHATSAPP_E164_BR.test(whatsappE164)) {
            mostrarErroCampo(inputWhatsapp, erroWhatsapp, "Informe um WhatsApp válido com DDD (ex.: (11) 99999-0000).");
            valido = false;
        }

        if (!valido) {
            focarPrimeiroCampoInvalido();
            return;
        }

        submitting = true;
        btnConfirmar.disabled = true;
        btnConfirmarTexto.textContent = "Confirmando...";

        fetch("/api/publico/agendamentos", {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Accept": "application/json"
            },
            body: JSON.stringify({
                nome: nome,
                whatsapp: whatsappE164,
                servicoId: Number(state.servicoId),
                profissionalId: Number(state.slot.profissionalId),
                inicio: state.slot.inicio
            })
        })
            .then(function (resp) {
                var retryAfter = resp.headers.get("Retry-After");
                return resp.json().catch(function () { return null; }).then(function (body) {
                    return { status: resp.status, body: body, retryAfter: retryAfter };
                });
            })
            .then(function (res) {
                if (res.status === 201 && res.body) {
                    exibirConfirmacao(res.body);
                    return;
                }
                if (res.status === 400 && res.body && res.body.campos) {
                    if (res.body.campos.nome) {
                        mostrarErroCampo(inputNome, erroNome, res.body.campos.nome);
                    }
                    if (res.body.campos.whatsapp) {
                        mostrarErroCampo(inputWhatsapp, erroWhatsapp, res.body.campos.whatsapp);
                    }
                    if (!res.body.campos.nome && !res.body.campos.whatsapp) {
                        formErro.textContent = res.body.mensagem || "Verifique os dados informados.";
                        formErro.hidden = false;
                    } else {
                        focarPrimeiroCampoInvalido();
                    }
                    return;
                }
                if (res.status === 409) {
                    formErro.textContent = (res.body && res.body.mensagem)
                        ? res.body.mensagem + " Atualizamos os horários livres."
                        : "Este horário acabou de ser ocupado. Atualizamos os horários livres.";
                    formErro.hidden = false;
                    state.slot = null;
                    carregarHorarios();
                    return;
                }
                if (res.status === 429) {
                    var espera = res.retryAfter ? " Tente novamente em " + res.retryAfter + "s." : "";
                    formErro.textContent = "Muitas tentativas em sequência." + espera;
                    formErro.hidden = false;
                    return;
                }
                formErro.textContent = (res.body && res.body.mensagem)
                    ? res.body.mensagem
                    : "Não foi possível concluir o agendamento. Tente novamente.";
                formErro.hidden = false;
            })
            .catch(function () {
                formErro.textContent = "Erro de conexão ao confirmar o agendamento. Tente novamente.";
                formErro.hidden = false;
            })
            .finally(function () {
                submitting = false;
                btnConfirmarTexto.textContent = "Confirmar agendamento";
                atualizarResumo();
            });
    }

    /* ---------- Listeners ---------- */

    serviceButtons.forEach(function (btn) {
        btn.addEventListener("click", function () {
            selecionarServico(btn, true);
        });
    });

    profButtons.forEach(function (btn) {
        btn.addEventListener("click", function () {
            selecionarProfissional(btn.dataset.profissionalId, btn.dataset.profissionalNome, true);
        });
    });

    dayButtons.forEach(function (btn) {
        btn.addEventListener("click", function () {
            selecionarData(btn.dataset.dia, true);
        });
    });

    if (dataInput) {
        dataInput.addEventListener("change", function () {
            selecionarData(dataInput.value, true);
        });
    }

    function atualizarBotoesCarrossel() {
        if (!diasStrip || !btnDiasAnterior || !btnDiasProximo) {
            return;
        }
        var maxScroll = diasStrip.scrollWidth - diasStrip.clientWidth;
        btnDiasAnterior.disabled = diasStrip.scrollLeft <= 2;
        btnDiasProximo.disabled = maxScroll <= 2 || diasStrip.scrollLeft >= maxScroll - 2;
    }

    if (diasStrip && btnDiasAnterior && btnDiasProximo) {
        btnDiasAnterior.addEventListener("click", function () {
            diasStrip.scrollBy({ left: -240, behavior: "smooth" });
        });
        btnDiasProximo.addEventListener("click", function () {
            diasStrip.scrollBy({ left: 240, behavior: "smooth" });
        });
        diasStrip.addEventListener("scroll", atualizarBotoesCarrossel, { passive: true });
        window.addEventListener("resize", atualizarBotoesCarrossel);
        atualizarBotoesCarrossel();
    }

    if (inputWhatsapp) {
        inputWhatsapp.addEventListener("input", function () {
            inputWhatsapp.value = mascararWhatsappNacional(inputWhatsapp.value);
        });
    }

    if (form) {
        form.addEventListener("submit", submeterAgendamento);
    }

    if (btnCopiarLink && confLinkAutoatendimento) {
        btnCopiarLink.addEventListener("click", function () {
            var texto = confLinkAutoatendimento.textContent || "";
            if (!texto || !navigator.clipboard || !navigator.clipboard.writeText) {
                return;
            }
            navigator.clipboard.writeText(texto).then(function () {
                if (confLinkCopiado) {
                    confLinkCopiado.hidden = false;
                }
            }).catch(function () { /* cópia opcional */ });
        });
    }

    if (btnNovo) {
        btnNovo.addEventListener("click", function () {
            confirmacaoWidget.hidden = true;
            fluxoSection.hidden = false;
            state.slot = null;
            limparErrosFormulario();
            atualizarResumo();
            if (state.servicoId) {
                carregarHorarios();
            }
        });
    }

    /* ---------- Hidratação inicial ---------- */

    var servicoInicialBtn = serviceButtons.find(function (b) {
        return b.dataset.servicoId === String(state.servicoId);
    });
    if (servicoInicialBtn) {
        state.servicoNome = servicoInicialBtn.dataset.servicoNome || "";
        state.servicoDuracao = servicoInicialBtn.dataset.servicoDuracao || "";
        state.servicoPreco = servicoInicialBtn.dataset.servicoPreco || "";
    }

    var profInicialBtn = profButtons.find(function (b) {
        return (b.dataset.profissionalId || "") === String(state.profissionalId);
    });
    if (profInicialBtn) {
        state.profissionalNome = profInicialBtn.dataset.profissionalNome || "Qualquer profissional disponível";
    }

    var initialSlots = horariosContainer.querySelectorAll(".slot-tile");
    Array.prototype.forEach.call(initialSlots, function (tile) {
        tile.addEventListener("click", function () {
            selecionarSlot(tile);
        });
    });

    filtrarProfissionaisPorServico();
    atualizarResumo();
})();

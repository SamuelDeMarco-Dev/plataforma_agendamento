(function () {
    "use strict";

    var app = document.getElementById("autoatendimento-app");
    if (!app) {
        return;
    }

    var token = app.dataset.token || "";
    var apiBase = "/api/publico/agendamentos/" + encodeURIComponent(token);

    var state = {
        data: app.dataset.dataInicial || app.dataset.hoje || "",
        slotInicio: "",
        ocupado: false
    };

    var statusBadge = document.getElementById("ag-status-badge");
    var agData = document.getElementById("ag-data");
    var agHorario = document.getElementById("ag-horario");
    var feedbackSucesso = document.getElementById("ag-feedback-sucesso");
    var feedbackErro = document.getElementById("ag-feedback-erro");
    var agBloqueio = document.getElementById("ag-bloqueio");
    var acoesPrincipais = document.getElementById("ag-acoes-principais");
    var acoesFinalizado = document.getElementById("ag-acoes-finalizado");

    var btnAbrirRemarcar = document.getElementById("btn-abrir-remarcar");
    var btnAbrirCancelar = document.getElementById("btn-abrir-cancelar");
    var painelCancelar = document.getElementById("painel-cancelar");
    var btnConfirmarCancelar = document.getElementById("btn-confirmar-cancelar");
    var btnVoltarCancelar = document.getElementById("btn-voltar-cancelar");

    var painelRemarcar = document.getElementById("painel-remarcar");
    var dataInput = document.getElementById("remarcar-data-input");
    var dayButtons = Array.prototype.slice.call(document.querySelectorAll("#remarcar-dias-strip .day-pill"));
    var diasStrip = document.getElementById("remarcar-dias-strip");
    var btnDiasAnterior = document.getElementById("btn-remarcar-dias-anterior");
    var btnDiasProximo = document.getElementById("btn-remarcar-dias-proximo");
    var horariosContainer = document.getElementById("remarcar-horarios");
    var remarcarErro = document.getElementById("remarcar-erro");
    var btnConfirmarRemarcar = document.getElementById("btn-confirmar-remarcar");
    var btnFecharRemarcar = document.getElementById("btn-fechar-remarcar");

    var activeFetch = null;

    var STATUS_ROTULOS = {
        AGENDADO: "Agendado",
        CONCLUIDO: "Concluído",
        CANCELADO: "Cancelado",
        NAO_COMPARECEU: "Não compareceu"
    };

    var STATUS_CLASSES = {
        AGENDADO: "ds-badge-destaque",
        CONCLUIDO: "ds-badge-sucesso",
        CANCELADO: "ds-badge-erro",
        NAO_COMPARECEU: "ds-badge-aviso"
    };

    function formatarDataBr(isoDate) {
        if (!isoDate || isoDate.length < 10) {
            return isoDate || "—";
        }
        var p = isoDate.slice(0, 10).split("-");
        return p.length === 3 ? p[2] + "/" + p[1] + "/" + p[0] : isoDate;
    }

    function formatarDataCurta(isoDate) {
        var p = isoDate.split("-");
        return p[2] + "/" + p[1];
    }

    function extrairHora(isoDateTime) {
        return isoDateTime && isoDateTime.length >= 16 ? isoDateTime.slice(11, 16) : "";
    }

    function limparFeedback() {
        feedbackSucesso.hidden = true;
        feedbackSucesso.textContent = "";
        feedbackErro.hidden = true;
        feedbackErro.textContent = "";
        remarcarErro.hidden = true;
        remarcarErro.textContent = "";
    }

    function atualizarResumoComResposta(dados) {
        if (agData) {
            agData.textContent = formatarDataBr(dados.inicio);
        }
        if (agHorario) {
            agHorario.textContent = extrairHora(dados.inicio) + " – " + extrairHora(dados.fim);
        }
        if (statusBadge) {
            statusBadge.className = "ds-badge " + (STATUS_CLASSES[dados.status] || "ds-badge-neutro");
            statusBadge.textContent = STATUS_ROTULOS[dados.status] || dados.status;
        }
        if (dados.podeAlterar) {
            acoesPrincipais.hidden = false;
            acoesFinalizado.hidden = true;
            agBloqueio.hidden = true;
        } else {
            acoesPrincipais.hidden = true;
            acoesFinalizado.hidden = false;
            painelCancelar.hidden = true;
            painelRemarcar.hidden = true;
            agBloqueio.textContent = dados.motivoBloqueio || "Este agendamento não pode mais ser alterado.";
            agBloqueio.hidden = false;
        }
    }

    function selecionarData(isoDate, recarregar) {
        if (!isoDate) {
            return;
        }
        state.data = isoDate;
        state.slotInicio = "";
        btnConfirmarRemarcar.disabled = true;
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
        if (recarregar) {
            carregarHorarios();
        }
    }

    function renderSkeleton() {
        remarcarErro.hidden = true;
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

    function sugerirProximoDia() {
        var dataConsulta = state.data;
        fetch(apiBase + "/horarios/proximo?data=" + encodeURIComponent(dataConsulta), {
            headers: { "Accept": "application/json" }
        })
            .then(function (resp) {
                return resp.status === 200 ? resp.json() : null;
            })
            .then(function (body) {
                if (state.data !== dataConsulta) {
                    return;
                }
                var box = horariosContainer.querySelector(".empty-state");
                if (!box) {
                    return;
                }
                var p = document.createElement("p");
                p.className = "empty-text";
                if (body && body.data) {
                    var btn = document.createElement("button");
                    btn.type = "button";
                    btn.className = "ds-btn ds-btn-secundario btn-sm";
                    btn.textContent = "Ver " + formatarDataCurta(body.data);
                    btn.addEventListener("click", function () {
                        selecionarData(body.data, true);
                    });
                    p.textContent = "Próximo dia com vaga: " + formatarDataCurta(body.data) + ". ";
                    p.appendChild(btn);
                } else {
                    p.textContent = "Não há outras vagas nos próximos 60 dias.";
                }
                box.appendChild(p);
            })
            .catch(function () { /* sugestão é opcional */ });
    }

    function renderHorarios(lista) {
        if (!lista || lista.length === 0) {
            renderVazio("Nenhum horário livre neste dia", "Escolha outra data para remarcar seu atendimento.");
            sugerirProximoDia();
            return;
        }
        horariosContainer.innerHTML = "";
        var grid = document.createElement("div");
        grid.className = "slots-grid";
        grid.setAttribute("role", "radiogroup");
        grid.setAttribute("aria-label", "Horários disponíveis para remarcação");

        lista.forEach(function (item) {
            var btn = document.createElement("button");
            btn.type = "button";
            btn.className = "slot-tile";
            btn.dataset.inicio = item.inicio;
            btn.setAttribute("aria-pressed", "false");

            var timeSpan = document.createElement("span");
            timeSpan.className = "slot-time";
            timeSpan.textContent = extrairHora(item.inicio);
            btn.appendChild(timeSpan);

            btn.addEventListener("click", function () {
                state.slotInicio = item.inicio;
                var tiles = horariosContainer.querySelectorAll(".slot-tile");
                Array.prototype.forEach.call(tiles, function (tile) {
                    var ativo = tile === btn;
                    tile.classList.toggle("is-selected", ativo);
                    tile.setAttribute("aria-pressed", String(ativo));
                });
                remarcarErro.hidden = true;
                btnConfirmarRemarcar.disabled = state.ocupado;
            });

            grid.appendChild(btn);
        });

        horariosContainer.appendChild(grid);
    }

    function carregarHorarios() {
        if (!state.data) {
            return;
        }
        if (activeFetch && typeof activeFetch.abort === "function") {
            activeFetch.abort();
        }
        activeFetch = typeof AbortController !== "undefined" ? new AbortController() : null;

        state.slotInicio = "";
        btnConfirmarRemarcar.disabled = true;
        renderSkeleton();

        fetch(apiBase + "/horarios?data=" + encodeURIComponent(state.data), {
            headers: { "Accept": "application/json" },
            signal: activeFetch ? activeFetch.signal : undefined
        })
            .then(function (resp) {
                var retryAfter = resp.headers.get("Retry-After");
                return resp.json().catch(function () { return null; }).then(function (body) {
                    if (!resp.ok) {
                        var msg = resp.status === 429
                            ? "Muitas tentativas em sequência."
                                + (retryAfter ? " Tente novamente em " + retryAfter + "s." : "")
                            : (body && body.mensagem) || "Não foi possível carregar os horários.";
                        throw new Error(msg);
                    }
                    return body;
                });
            })
            .then(function (lista) {
                remarcarErro.hidden = true;
                renderHorarios(lista);
            })
            .catch(function (err) {
                if (err && err.name === "AbortError") {
                    return;
                }
                remarcarErro.textContent = (err && err.message) || "Erro ao consultar horários.";
                remarcarErro.hidden = false;
                renderVazio("Não foi possível consultar horários", "Tente novamente em instantes.");
            });
    }

    function executarCancelamento() {
        if (state.ocupado) {
            return;
        }
        limparFeedback();
        state.ocupado = true;
        btnConfirmarCancelar.disabled = true;
        btnConfirmarCancelar.textContent = "Cancelando...";

        fetch(apiBase + "/cancelar", {
            method: "POST",
            headers: { "Accept": "application/json" }
        })
            .then(function (resp) {
                var retryAfter = resp.headers.get("Retry-After");
                return resp.json().catch(function () { return null; }).then(function (body) {
                    return { status: resp.status, body: body, retryAfter: retryAfter };
                });
            })
            .then(function (res) {
                if (res.status === 200 && res.body) {
                    atualizarResumoComResposta(res.body);
                    feedbackSucesso.textContent = "Agendamento cancelado com sucesso.";
                    feedbackSucesso.hidden = false;
                    return;
                }
                if (res.status === 429) {
                    var espera = res.retryAfter ? " Tente novamente em " + res.retryAfter + "s." : "";
                    feedbackErro.textContent = "Muitas tentativas em sequência." + espera;
                    feedbackErro.hidden = false;
                    return;
                }
                feedbackErro.textContent = (res.body && res.body.mensagem)
                    || "Não foi possível cancelar o agendamento.";
                feedbackErro.hidden = false;
                painelCancelar.hidden = true;
            })
            .catch(function () {
                feedbackErro.textContent = "Erro de conexão ao cancelar. Tente novamente.";
                feedbackErro.hidden = false;
            })
            .finally(function () {
                state.ocupado = false;
                btnConfirmarCancelar.disabled = false;
                btnConfirmarCancelar.textContent = "Sim, cancelar agendamento";
            });
    }

    function executarRemarcacao() {
        if (state.ocupado || !state.slotInicio) {
            return;
        }
        limparFeedback();
        state.ocupado = true;
        btnConfirmarRemarcar.disabled = true;
        btnConfirmarRemarcar.textContent = "Remarcando...";

        fetch(apiBase + "/remarcar", {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Accept": "application/json"
            },
            body: JSON.stringify({ inicio: state.slotInicio })
        })
            .then(function (resp) {
                var retryAfter = resp.headers.get("Retry-After");
                return resp.json().catch(function () { return null; }).then(function (body) {
                    return { status: resp.status, body: body, retryAfter: retryAfter };
                });
            })
            .then(function (res) {
                if (res.status === 200 && res.body) {
                    atualizarResumoComResposta(res.body);
                    painelRemarcar.hidden = true;
                    state.slotInicio = "";
                    feedbackSucesso.textContent = "Agendamento remarcado para "
                        + formatarDataBr(res.body.inicio) + " às " + extrairHora(res.body.inicio) + ".";
                    feedbackSucesso.hidden = false;
                    window.scrollTo({ top: 0, behavior: "smooth" });
                    return;
                }
                if (res.status === 409) {
                    remarcarErro.textContent = ((res.body && res.body.mensagem)
                        || "Este horário não está mais disponível.") + " Atualizamos os horários livres.";
                    remarcarErro.hidden = false;
                    carregarHorarios();
                    return;
                }
                if (res.status === 429) {
                    var espera = res.retryAfter ? " Tente novamente em " + res.retryAfter + "s." : "";
                    remarcarErro.textContent = "Muitas tentativas em sequência." + espera;
                    remarcarErro.hidden = false;
                    return;
                }
                remarcarErro.textContent = (res.body && res.body.mensagem)
                    || "Não foi possível remarcar o agendamento.";
                remarcarErro.hidden = false;
            })
            .catch(function () {
                remarcarErro.textContent = "Erro de conexão ao remarcar. Tente novamente.";
                remarcarErro.hidden = false;
            })
            .finally(function () {
                state.ocupado = false;
                btnConfirmarRemarcar.textContent = "Confirmar novo horário";
                btnConfirmarRemarcar.disabled = !state.slotInicio;
            });
    }

    if (btnAbrirRemarcar) {
        btnAbrirRemarcar.addEventListener("click", function () {
            limparFeedback();
            painelCancelar.hidden = true;
            painelRemarcar.hidden = false;
            carregarHorarios();
            if (painelRemarcar.scrollIntoView) {
                painelRemarcar.scrollIntoView({ behavior: "smooth", block: "start" });
            }
        });
    }

    if (btnFecharRemarcar) {
        btnFecharRemarcar.addEventListener("click", function () {
            painelRemarcar.hidden = true;
        });
    }

    if (btnAbrirCancelar) {
        btnAbrirCancelar.addEventListener("click", function () {
            limparFeedback();
            painelRemarcar.hidden = true;
            painelCancelar.hidden = false;
            if (painelCancelar.scrollIntoView) {
                painelCancelar.scrollIntoView({ behavior: "smooth", block: "center" });
            }
        });
    }

    if (btnVoltarCancelar) {
        btnVoltarCancelar.addEventListener("click", function () {
            painelCancelar.hidden = true;
        });
    }

    if (btnConfirmarCancelar) {
        btnConfirmarCancelar.addEventListener("click", executarCancelamento);
    }

    if (btnConfirmarRemarcar) {
        btnConfirmarRemarcar.addEventListener("click", executarRemarcacao);
    }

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
})();

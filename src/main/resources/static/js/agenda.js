(function () {
    "use strict";

    var app = document.getElementById("agenda-app");
    if (!app) {
        return;
    }

    var PASSO = 30;          // minutos por linha
    var ALTURA = 28;         // px por linha
    var PADRAO_INI = 7 * 60; // 07:00
    var PADRAO_FIM = 20 * 60; // 20:00
    var DIAS = ["Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado", "Domingo"];
    var DIAS_CURTOS = ["seg", "ter", "qua", "qui", "sex", "sáb", "dom"];
    var ICONES = { AGENDADO: "●", CONCLUIDO: "✓", NAO_COMPARECEU: "!", CANCELADO: "✕" };
    var mobile = window.matchMedia("(max-width: 720px)");

    var el = {
        grade: document.getElementById("ag-grade"),
        titulo: document.getElementById("ag-titulo"),
        data: document.getElementById("ag-data"),
        prof: document.getElementById("ag-prof"),
        cancelados: document.getElementById("ag-cancelados"),
        abas: document.getElementById("ag-abas"),
        erro: document.getElementById("ag-erro"),
        modal: document.getElementById("ag-modal"),
        modalTitulo: document.getElementById("ag-modal-titulo"),
        modalConteudo: document.getElementById("ag-modal-conteudo")
    };
    var csrf = document.getElementById("agenda-csrf");
    var api = app.getAttribute("data-api");
    var urlNovo = app.getAttribute("data-novo");
    var base = app.getAttribute("data-base");

    var salvo = {};
    try {
        salvo = JSON.parse(window.sessionStorage.getItem("agenda.estado") || "{}");
    } catch (e) {
        salvo = {};
    }
    var vindoDeAcao = !!document.querySelector(".ds-alerta-sucesso, .ds-alerta-erro");
    var parametros = new URLSearchParams(window.location.search);
    var estado = {
        visao: salvo.visao === "semana" ? "semana" : "dia",
        data: parametros.get("data") || (vindoDeAcao && salvo.data) || app.getAttribute("data-data"),
        prof: salvo.prof || "",
        cancelados: salvo.cancelados !== false,
        profMobile: null,
        dados: null
    };

    // ---------- datas ----------
    function pad(n) { return (n < 10 ? "0" : "") + n; }
    function iso(d) { return d.getFullYear() + "-" + pad(d.getMonth() + 1) + "-" + pad(d.getDate()); }
    function parseDia(s) {
        var p = s.split("-");
        return new Date(Number(p[0]), Number(p[1]) - 1, Number(p[2]));
    }
    function somaDias(s, n) {
        var d = parseDia(s);
        d.setDate(d.getDate() + n);
        return iso(d);
    }
    function inicioSemana(s) {
        var d = parseDia(s);
        var idx = (d.getDay() + 6) % 7; // segunda = 0
        d.setDate(d.getDate() - idx);
        return iso(d);
    }
    function isoDow(s) { return ((parseDia(s).getDay() + 6) % 7) + 1; }
    function minutos(hhmm) {
        var p = hhmm.split(":");
        return Number(p[0]) * 60 + Number(p[1]);
    }
    function minDoDia(dataHora) { return minutos(dataHora.slice(11, 16)); }
    function hhmm(min) { return pad(Math.floor(min / 60)) + ":" + pad(min % 60); }
    function fmtCurta(s) {
        var p = s.split("-");
        return p[2] + "/" + p[1];
    }
    function visaoEfetiva() { return mobile.matches ? "dia" : estado.visao; }
    function periodo() {
        if (visaoEfetiva() === "semana") {
            var ini = inicioSemana(estado.data);
            return { inicio: ini, fim: somaDias(ini, 6) };
        }
        return { inicio: estado.data, fim: estado.data };
    }

    function persistir() {
        try {
            window.sessionStorage.setItem("agenda.estado", JSON.stringify({
                visao: estado.visao, data: estado.data, prof: estado.prof, cancelados: estado.cancelados
            }));
        } catch (e) { /* armazenamento indisponível */ }
    }

    // ---------- DOM helpers ----------
    function criar(tag, classe, texto) {
        var n = document.createElement(tag);
        if (classe) { n.className = classe; }
        if (texto !== undefined && texto !== null) { n.textContent = texto; }
        return n;
    }

    // ---------- carregamento ----------
    function carregar() {
        var p = periodo();
        var url = api + "?inicio=" + p.inicio + "&fim=" + p.fim;
        el.grade.setAttribute("aria-busy", "true");
        window.fetch(url, { headers: { "Accept": "application/json" }, credentials: "same-origin" })
            .then(function (r) {
                if (!r.ok) { throw new Error("Falha ao carregar a agenda (" + r.status + ")."); }
                return r.json();
            })
            .then(function (dados) {
                estado.dados = dados;
                el.erro.hidden = true;
                desenhar();
            })
            .catch(function (e) {
                el.erro.textContent = e.message || "Não foi possível carregar a agenda.";
                el.erro.hidden = false;
            })
            .then(function () { el.grade.setAttribute("aria-busy", "false"); });
    }

    // ---------- expediente ----------
    function faixasDe(prof, dow) {
        return prof.expediente.filter(function (f) { return f.diaSemana === dow; })
            .map(function (f) { return [minutos(f.inicio), minutos(f.fim)]; });
    }
    function unir(faixas) {
        var ord = faixas.slice().sort(function (a, b) { return a[0] - b[0]; });
        var out = [];
        ord.forEach(function (f) {
            var ult = out[out.length - 1];
            if (ult && f[0] <= ult[1]) { ult[1] = Math.max(ult[1], f[1]); } else { out.push([f[0], f[1]]); }
        });
        return out;
    }
    function complemento(faixas, ini, fim) {
        var out = [];
        var cursor = ini;
        unir(faixas).forEach(function (f) {
            if (f[0] > cursor) { out.push([cursor, Math.min(f[0], fim)]); }
            cursor = Math.max(cursor, f[1]);
        });
        if (cursor < fim) { out.push([cursor, fim]); }
        return out.filter(function (f) { return f[1] > f[0]; });
    }

    function profissionaisVisiveis() {
        var lista = estado.dados.profissionais.filter(function (p) {
            return p.ativo || estado.dados.agendamentos.some(function (a) { return a.profissionalId === p.id; });
        });
        if (estado.prof) {
            lista = lista.filter(function (p) { return String(p.id) === String(estado.prof); });
        }
        return lista;
    }

    // ---------- colunas ----------
    function montarColunas() {
        var profs = profissionaisVisiveis();
        var colunas = [];
        if (visaoEfetiva() === "semana") {
            var ini = inicioSemana(estado.data);
            for (var i = 0; i < 7; i++) {
                var dia = somaDias(ini, i);
                colunas.push({ dia: dia, profs: profs, rotulo: DIAS_CURTOS[i] + " " + fmtCurta(dia), id: null });
            }
        } else if (mobile.matches) {
            var escolhido = profs.filter(function (p) { return String(p.id) === String(estado.profMobile); })[0] || profs[0];
            if (escolhido) {
                estado.profMobile = escolhido.id;
                colunas.push({ dia: estado.data, profs: [escolhido], rotulo: escolhido.nome, id: escolhido.id });
            }
        } else {
            profs.forEach(function (p) {
                colunas.push({ dia: estado.data, profs: [p], rotulo: p.nome, id: p.id });
            });
        }
        return colunas;
    }

    function agendamentosDaColuna(col) {
        var ids = col.profs.map(function (p) { return p.id; });
        return estado.dados.agendamentos.filter(function (a) {
            if (a.inicio.slice(0, 10) !== col.dia || ids.indexOf(a.profissionalId) < 0) { return false; }
            return estado.cancelados || a.status !== "CANCELADO";
        });
    }

    function faixaDaGrade(colunas) {
        var ini = null;
        var fim = null;
        function acumula(a, b) {
            ini = ini === null ? a : Math.min(ini, a);
            fim = fim === null ? b : Math.max(fim, b);
        }
        colunas.forEach(function (col) {
            var dow = isoDow(col.dia);
            col.profs.forEach(function (p) {
                faixasDe(p, dow).forEach(function (f) { acumula(f[0], f[1]); });
            });
            agendamentosDaColuna(col).forEach(function (a) {
                acumula(minDoDia(a.inicio), a.fim.slice(0, 10) > a.inicio.slice(0, 10) ? 24 * 60 : minDoDia(a.fim));
            });
        });
        if (ini === null) { ini = PADRAO_INI; fim = PADRAO_FIM; }
        ini = Math.min(Math.floor(ini / 60) * 60, PADRAO_INI);
        fim = Math.max(Math.ceil(fim / 60) * 60, PADRAO_FIM);
        return { ini: Math.max(0, ini), fim: Math.min(24 * 60, fim) };
    }

    function posicionar(no, ini, fim, faixa) {
        var topo = (Math.max(ini, faixa.ini) - faixa.ini) / PASSO * ALTURA;
        var altura = (Math.min(fim, faixa.fim) - Math.max(ini, faixa.ini)) / PASSO * ALTURA;
        no.style.top = topo + "px";
        no.style.height = Math.max(altura, 20) + "px";
    }

    function lanes(itens) {
        var ord = itens.slice().sort(function (a, b) { return a.ini - b.ini || b.fim - a.fim; });
        var grupos = [];
        var grupo = null;
        ord.forEach(function (it) {
            if (!grupo || it.ini >= grupo.fim) {
                grupo = { fim: it.fim, itens: [], faixas: [] };
                grupos.push(grupo);
            }
            var lane = 0;
            while (grupo.faixas[lane] !== undefined && grupo.faixas[lane] > it.ini) { lane++; }
            grupo.faixas[lane] = it.fim;
            it.lane = lane;
            it.grupo = grupo;
            grupo.fim = Math.max(grupo.fim, it.fim);
            grupo.itens.push(it);
        });
        ord.forEach(function (it) { it.total = it.grupo.faixas.length; });
        return ord;
    }

    // ---------- desenho ----------
    function desenhar() {
        var dados = estado.dados;
        var p = periodo();
        el.titulo.textContent = visaoEfetiva() === "semana"
            ? "Semana de " + fmtCurta(p.inicio) + " a " + fmtCurta(p.fim) + "/" + p.fim.slice(0, 4)
            : DIAS[isoDow(estado.data) - 1] + ", " + fmtCurta(estado.data) + "/" + estado.data.slice(0, 4);
        el.data.value = estado.data;
        desenharAbas();

        var colunas = montarColunas();
        el.grade.textContent = "";
        if (!colunas.length) {
            el.grade.appendChild(criar("p", "ds-muted ag-vazio", "Nenhum profissional cadastrado."));
            return;
        }
        var faixa = faixaDaGrade(colunas);
        var linhas = (faixa.fim - faixa.ini) / PASSO;
        el.grade.style.setProperty("--ag-colunas", colunas.length);
        el.grade.style.setProperty("--ag-altura", (linhas * ALTURA) + "px");

        var cab = criar("div", "ag-cab");
        cab.appendChild(criar("div", "ag-canto"));
        colunas.forEach(function (c) {
            var h = criar("div", "ag-cab-col", c.rotulo);
            if (c.dia === hojeIso()) { h.classList.add("ag-hoje"); }
            cab.appendChild(h);
        });
        el.grade.appendChild(cab);

        var corpo = criar("div", "ag-corpo");
        var eixo = criar("div", "ag-eixo");
        for (var m = faixa.ini; m < faixa.fim; m += 60) {
            var rot = criar("div", "ag-hora", hhmm(m));
            rot.style.top = ((m - faixa.ini) / PASSO * ALTURA) + "px";
            eixo.appendChild(rot);
        }
        corpo.appendChild(eixo);
        colunas.forEach(function (c) { corpo.appendChild(desenharColuna(c, faixa, dados)); });
        el.grade.appendChild(corpo);
        atualizarAgora();
    }

    function desenharColuna(col, faixa, dados) {
        var no = criar("div", "ag-coluna");
        no.setAttribute("data-dia", col.dia);
        if (col.id !== null) { no.setAttribute("data-prof", col.id); }
        if (col.dia === hojeIso()) { no.classList.add("ag-hoje"); }
        var dow = isoDow(col.dia);

        // fora do expediente
        var todas = [];
        col.profs.forEach(function (p) {
            faixasDe(p, dow).forEach(function (f) { todas.push(f); });
        });
        complemento(todas, faixa.ini, faixa.fim).forEach(function (f) {
            var h = criar("div", "ag-fora");
            h.title = "Fora do expediente";
            posicionar(h, f[0], f[1], faixa);
            h.style.minHeight = "0";
            h.style.height = ((f[1] - f[0]) / PASSO * ALTURA) + "px";
            no.appendChild(h);
        });

        // bloqueios
        var unico = col.profs.length === 1 ? col.profs[0].id : null;
        var diaIni = col.dia + "T00:00";
        var diaFim = somaDias(col.dia, 1) + "T00:00";
        dados.bloqueios.forEach(function (b) {
            if (b.profissionalId !== null && b.profissionalId !== unico) { return; }
            if (b.fim <= diaIni || b.inicio >= diaFim) { return; }
            var ini = b.inicio < diaIni ? 0 : minDoDia(b.inicio);
            var fim = b.fim >= diaFim ? 24 * 60 : minDoDia(b.fim);
            if (fim <= faixa.ini || ini >= faixa.fim) { return; }
            var h = criar("div", "ag-fora ag-bloqueio");
            h.title = "Bloqueio: " + (b.motivo || "sem motivo");
            h.appendChild(criar("span", "ag-bloqueio-txt", "Bloqueio · " + (b.motivo || "")));
            var topo = (Math.max(ini, faixa.ini) - faixa.ini) / PASSO * ALTURA;
            h.style.top = topo + "px";
            h.style.height = ((Math.min(fim, faixa.fim) - Math.max(ini, faixa.ini)) / PASSO * ALTURA) + "px";
            no.appendChild(h);
        });

        // cliques em horário vazio
        no.addEventListener("click", function (ev) {
            if (ev.target.closest(".ag-card")) { return; }
            var y = ev.clientY - no.getBoundingClientRect().top;
            var min = faixa.ini + Math.floor(y / ALTURA) * PASSO;
            var prof = col.id !== null ? col.id : (estado.prof || "");
            var url = urlNovo + "?novoInicio=" + col.dia + "T" + hhmm(min)
                + (prof ? "&novoProfissionalId=" + prof : "") + "#novo-agendamento";
            window.location.href = url;
        });

        // cards
        var itens = agendamentosDaColuna(col).map(function (a) {
            var fimMin = a.fim.slice(0, 10) > a.inicio.slice(0, 10) ? 24 * 60 : minDoDia(a.fim);
            return { a: a, ini: minDoDia(a.inicio), fim: Math.max(fimMin, minDoDia(a.inicio) + 15) };
        });
        lanes(itens).forEach(function (it) {
            no.appendChild(desenharCard(it, faixa));
        });
        return no;
    }

    function desenharCard(it, faixa) {
        var a = it.a;
        var card = criar("button", "ag-card ag-st-" + a.status);
        card.type = "button";
        card.setAttribute("data-id", a.id);
        card.setAttribute("aria-label", a.cliente + ", " + a.servico + ", " + a.inicio.slice(11, 16) + " às "
            + a.fim.slice(11, 16) + ", " + a.statusRotulo);
        posicionar(card, it.ini, it.fim, faixa);
        var largura = 100 / it.total;
        card.style.left = "calc(" + (it.lane * largura) + "% + 2px)";
        card.style.width = "calc(" + largura + "% - 4px)";
        var topo = criar("span", "ag-card-topo");
        topo.appendChild(criar("span", "ag-card-icone", ICONES[a.status] || "•")).setAttribute("aria-hidden", "true");
        topo.appendChild(criar("strong", "ag-card-cliente", a.cliente));
        card.appendChild(topo);
        card.appendChild(criar("span", "ag-card-servico", a.servico));
        card.appendChild(criar("span", "ag-card-hora tabular",
            a.inicio.slice(11, 16) + " – " + a.fim.slice(11, 16) + " · " + a.statusRotulo));
        card.addEventListener("click", function (ev) {
            ev.stopPropagation();
            abrirDetalhes(a);
        });
        return card;
    }

    function desenharAbas() {
        el.abas.textContent = "";
        if (!mobile.matches || !estado.dados) { return; }
        profissionaisVisiveis().forEach(function (p) {
            var b = criar("button", "ds-btn ds-btn-secundario admin-btn-sm ag-aba", p.nome);
            b.type = "button";
            b.setAttribute("role", "tab");
            var ativa = String(p.id) === String(estado.profMobile) ||
                (estado.profMobile === null && p === profissionaisVisiveis()[0]);
            b.setAttribute("aria-selected", ativa ? "true" : "false");
            b.addEventListener("click", function () {
                estado.profMobile = p.id;
                desenhar();
            });
            el.abas.appendChild(b);
        });
    }

    // ---------- linha da hora atual ----------
    function hojeIso() {
        var a = estado.dados && estado.dados.agora;
        return a ? a.slice(0, 10) : iso(new Date());
    }
    function atualizarAgora() {
        document.querySelectorAll(".ag-agora").forEach(function (n) { n.remove(); });
        var agora = estado.dados && estado.dados.agora;
        if (!agora) { return; }
        var faixa = faixaDaGrade(montarColunas());
        var min = minDoDia(agora);
        if (min < faixa.ini || min > faixa.fim) { return; }
        document.querySelectorAll(".ag-coluna.ag-hoje").forEach(function (c) {
            var linha = criar("div", "ag-agora");
            linha.title = "Agora: " + hhmm(min);
            linha.style.top = ((min - faixa.ini) / PASSO * ALTURA) + "px";
            c.appendChild(linha);
        });
    }

    // ---------- detalhes ----------
    function campo(rotulo, valor) {
        var linha = criar("div", "ag-det-linha");
        linha.appendChild(criar("dt", "ag-det-rotulo", rotulo));
        linha.appendChild(criar("dd", "ag-det-valor", valor));
        return linha;
    }
    function formAcao(a, caminho, rotulo, classe, confirmar, extra) {
        var f = criar("form", "admin-inline-form");
        f.method = "post";
        f.action = base + "/agendamentos/" + a.id + "/" + caminho;
        if (confirmar) { f.setAttribute("data-confirm", confirmar); }
        function oculto(nome, valor) {
            var i = document.createElement("input");
            i.type = "hidden";
            i.name = nome;
            i.value = valor;
            f.appendChild(i);
        }
        oculto("origem", "agenda");
        if (csrf) { oculto(csrf.getAttribute("data-param"), csrf.getAttribute("data-token")); }
        if (extra) { extra(f); }
        var b = criar("button", "ds-btn admin-btn-sm " + classe, rotulo);
        b.type = "submit";
        f.appendChild(b);
        return f;
    }
    function abrirDetalhes(a) {
        el.modalTitulo.textContent = a.cliente;
        var c = el.modalConteudo;
        c.textContent = "";
        var badge = criar("p", "");
        badge.appendChild(criar("span", "ag-chip ag-st-" + a.status, (ICONES[a.status] || "•") + " " + a.statusRotulo));
        c.appendChild(badge);
        var dl = criar("dl", "ag-det");
        dl.appendChild(campo("Serviço", a.servico));
        dl.appendChild(campo("Data", fmtCurta(a.inicio.slice(0, 10)) + "/" + a.inicio.slice(0, 4)));
        dl.appendChild(campo("Horário", a.inicio.slice(11, 16) + " – " + a.fim.slice(11, 16)));
        var prof = estado.dados.profissionais.filter(function (p) { return p.id === a.profissionalId; })[0];
        dl.appendChild(campo("Profissional", prof ? prof.nome : ""));
        dl.appendChild(campo("Telefone", a.telefone || "—"));
        c.appendChild(dl);

        var acoes = criar("div", "admin-actions ag-acoes");
        if (a.ativo) {
            if (a.waConfirmar && a.waConfirmar.indexOf("https://wa.me/") === 0) {
                acoes.appendChild(linkWa(a.waConfirmar, "Confirmar no WhatsApp"));
            }
            if (a.waLembrar && a.waLembrar.indexOf("https://wa.me/") === 0) {
                acoes.appendChild(linkWa(a.waLembrar, "Lembrar no WhatsApp"));
            }
            acoes.appendChild(formAcao(a, "concluir", "Concluir", "admin-btn-sucesso"));
            acoes.appendChild(formAcao(a, "nao-compareceu", "Faltou", "admin-btn-aviso",
                "Marcar este agendamento como não comparecimento?"));
            acoes.appendChild(formAcao(a, "cancelar", "Cancelar", "admin-btn-perigo-suave",
                "Cancelar este agendamento? A ação não pode ser desfeita."));
            c.appendChild(acoes);

            var rem = criar("form", "ag-remarcar");
            rem.method = "post";
            rem.action = base + "/agendamentos/" + a.id + "/remarcar";
            var lab = criar("label", "ds-rotulo", "Remarcar para");
            lab.setAttribute("for", "ag-novo-inicio");
            var inp = document.createElement("input");
            inp.type = "datetime-local";
            inp.id = "ag-novo-inicio";
            inp.name = "novoInicio";
            inp.required = true;
            inp.className = "ds-input tabular";
            inp.value = a.inicio;
            var o = document.createElement("input");
            o.type = "hidden"; o.name = "origem"; o.value = "agenda";
            rem.appendChild(lab); rem.appendChild(inp); rem.appendChild(o);
            if (csrf) {
                var t = document.createElement("input");
                t.type = "hidden"; t.name = csrf.getAttribute("data-param"); t.value = csrf.getAttribute("data-token");
                rem.appendChild(t);
            }
            var bs = criar("button", "ds-btn ds-btn-primario admin-btn-sm", "Remarcar");
            bs.type = "submit";
            rem.appendChild(bs);
            c.appendChild(rem);
        } else {
            c.appendChild(criar("p", "ds-muted", "Agendamento finalizado: não há ações disponíveis."));
        }
        if (typeof el.modal.showModal === "function") {
            el.modal.showModal();
        } else {
            el.modal.setAttribute("open", "");
        }
    }
    function linkWa(href, texto) {
        var l = criar("a", "ds-btn ds-btn-secundario admin-btn-sm", texto);
        l.href = href;
        l.target = "_blank";
        l.rel = "noopener noreferrer";
        return l;
    }
    document.getElementById("ag-modal-fechar").addEventListener("click", function () { el.modal.close(); });
    el.modal.addEventListener("click", function (ev) {
        if (ev.target === el.modal) { el.modal.close(); }
    });

    // ---------- controles ----------
    function irPara(data) {
        estado.data = data;
        persistir();
        carregar();
    }
    function passo() { return visaoEfetiva() === "semana" ? 7 : 1; }
    document.getElementById("ag-hoje").addEventListener("click", function () {
        irPara(estado.dados ? estado.dados.agora.slice(0, 10) : iso(new Date()));
    });
    document.getElementById("ag-ant").addEventListener("click", function () { irPara(somaDias(estado.data, -passo())); });
    document.getElementById("ag-prox").addEventListener("click", function () { irPara(somaDias(estado.data, passo())); });
    el.data.addEventListener("change", function () { if (el.data.value) { irPara(el.data.value); } });
    el.prof.addEventListener("change", function () {
        estado.prof = el.prof.value;
        estado.profMobile = el.prof.value ? Number(el.prof.value) : null;
        persistir();
        carregar();
    });
    el.cancelados.addEventListener("change", function () {
        estado.cancelados = el.cancelados.checked;
        persistir();
        desenhar();
    });
    document.querySelectorAll("[data-visao]").forEach(function (b) {
        b.addEventListener("click", function () {
            estado.visao = b.getAttribute("data-visao");
            marcarVisao();
            persistir();
            carregar();
        });
    });
    function marcarVisao() {
        document.querySelectorAll("[data-visao]").forEach(function (b) {
            b.setAttribute("aria-pressed", b.getAttribute("data-visao") === estado.visao ? "true" : "false");
        });
    }
    var onMudancaTela = function () { if (estado.dados) { carregar(); } };
    if (mobile.addEventListener) { mobile.addEventListener("change", onMudancaTela); }

    el.prof.value = estado.prof;
    el.cancelados.checked = estado.cancelados;
    marcarVisao();
    carregar();
    window.setInterval(function () {
        if (!estado.dados) { return; }
        // avança o relógio do servidor em 1 minuto a cada tick
        var a = estado.dados.agora;
        var d = new Date(Number(a.slice(0, 4)), Number(a.slice(5, 7)) - 1, Number(a.slice(8, 10)),
            Number(a.slice(11, 13)), Number(a.slice(14, 16)) + 1);
        estado.dados.agora = iso(d) + "T" + pad(d.getHours()) + ":" + pad(d.getMinutes());
        atualizarAgora();
    }, 60000);
})();

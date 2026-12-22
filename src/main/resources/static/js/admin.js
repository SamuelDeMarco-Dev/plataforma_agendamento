(function () {
    "use strict";

    // Confirmação antes de ações destrutivas: <form data-confirm="mensagem">
    document.addEventListener("submit", function (event) {
        var mensagem = event.target.getAttribute && event.target.getAttribute("data-confirm");
        if (mensagem && !window.confirm(mensagem)) {
            event.preventDefault();
        }
    });

    // Em telas estreitas, mantém a aba ativa visível na barra inferior e foca o primeiro campo inválido.
    document.addEventListener("DOMContentLoaded", function () {
        var ativa = document.querySelector(".admin-nav-link[aria-current='page']");
        if (ativa && ativa.scrollIntoView) {
            ativa.scrollIntoView({ block: "nearest", inline: "center" });
        }

        var primeiroInvalido = document.querySelector("[aria-invalid='true'], .is-invalid");
        if (!primeiroInvalido) {
            var erroCampo = document.querySelector(".ds-erro");
            if (erroCampo && erroCampo.closest) {
                var bloco = erroCampo.closest(".ds-campo");
                primeiroInvalido = bloco && bloco.querySelector("input, select, textarea");
            }
        }
        if (primeiroInvalido) {
            if (primeiroInvalido.scrollIntoView) {
                primeiroInvalido.scrollIntoView({ behavior: "smooth", block: "center" });
            }
            if (primeiroInvalido.focus) {
                primeiroInvalido.focus();
            }
        }
    });
})();

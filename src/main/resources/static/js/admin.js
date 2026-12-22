(function () {
    "use strict";

    // Confirmação antes de ações destrutivas: <form data-confirm="mensagem">
    document.addEventListener("submit", function (event) {
        var mensagem = event.target.getAttribute && event.target.getAttribute("data-confirm");
        if (mensagem && !window.confirm(mensagem)) {
            event.preventDefault();
        }
    });

    // Em telas estreitas, mantém a aba ativa visível na navegação rolável.
    document.addEventListener("DOMContentLoaded", function () {
        var ativa = document.querySelector(".nav-pill[aria-current='page']");
        if (ativa && ativa.scrollIntoView) {
            ativa.scrollIntoView({ block: "nearest", inline: "center" });
        }
    });
})();

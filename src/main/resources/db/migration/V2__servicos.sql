-- Catálogo de serviços oferecidos (issue #13).
CREATE TABLE servico (
    id               BIGSERIAL      PRIMARY KEY,
    nome             VARCHAR(100)   NOT NULL,
    descricao        VARCHAR(500),
    duracao_minutos  INTEGER        NOT NULL CHECK (duracao_minutos > 0),
    preco            NUMERIC(10, 2) NOT NULL CHECK (preco >= 0),
    ativo            BOOLEAN        NOT NULL DEFAULT TRUE
);

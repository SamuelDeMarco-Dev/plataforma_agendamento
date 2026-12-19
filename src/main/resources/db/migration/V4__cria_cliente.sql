-- Cadastro de clientes (issue #15).
CREATE TABLE cliente (
    id         BIGSERIAL     PRIMARY KEY,
    nome       VARCHAR(120)  NOT NULL,
    email      VARCHAR(160)  NOT NULL,
    telefone   VARCHAR(20)   NOT NULL,
    CONSTRAINT uk_cliente_email UNIQUE (email)
);

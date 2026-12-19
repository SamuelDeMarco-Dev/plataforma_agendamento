-- Usuários e papéis para autenticação JWT (issue #18).
CREATE TABLE usuario (
    id          BIGSERIAL     PRIMARY KEY,
    email       VARCHAR(160)  NOT NULL,
    senha_hash  VARCHAR(100)  NOT NULL,
    papel       VARCHAR(20)   NOT NULL,
    CONSTRAINT uk_usuario_email UNIQUE (email),
    CONSTRAINT ck_usuario_papel CHECK (papel IN ('ADMIN', 'CLIENTE'))
);

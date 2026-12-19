-- Migration inicial: tabela de metadados da aplicação (valida o pipeline do Flyway).
-- As tabelas de domínio serão adicionadas em migrations futuras.
CREATE TABLE app_info (
    id         BIGINT       PRIMARY KEY,
    versao     VARCHAR(50)  NOT NULL,
    criado_em  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO app_info (id, versao) VALUES (1, '0.0.1');

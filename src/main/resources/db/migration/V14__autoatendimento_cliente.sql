-- Autoatendimento do cliente (issue #91): token público por agendamento e antecedência mínima configurável.
ALTER TABLE agendamento ADD COLUMN token_publico VARCHAR(64);
UPDATE agendamento
SET token_publico = REPLACE(CAST(GEN_RANDOM_UUID() AS VARCHAR(36)), '-', '')
WHERE token_publico IS NULL;
ALTER TABLE agendamento ALTER COLUMN token_publico SET NOT NULL;
ALTER TABLE agendamento ADD CONSTRAINT uk_agendamento_token_publico UNIQUE (token_publico);

ALTER TABLE estabelecimento ADD COLUMN antecedencia_minima_horas INTEGER NOT NULL DEFAULT 2;
ALTER TABLE estabelecimento ADD CONSTRAINT ck_estabelecimento_antecedencia_minima
    CHECK (antecedencia_minima_horas >= 0);

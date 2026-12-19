-- Profissionais, serviços que atendem e horários de atendimento semanais.
CREATE TABLE profissional (
    id     BIGSERIAL     PRIMARY KEY,
    nome   VARCHAR(120)  NOT NULL,
    email  VARCHAR(160)  NOT NULL UNIQUE,
    ativo  BOOLEAN       NOT NULL DEFAULT TRUE
);

-- Serviços (tabela servico, V2) atendidos pelo profissional.
CREATE TABLE profissional_servico (
    profissional_id  BIGINT  NOT NULL REFERENCES profissional (id) ON DELETE CASCADE,
    servico_id       BIGINT  NOT NULL REFERENCES servico (id),
    PRIMARY KEY (profissional_id, servico_id)
);

CREATE TABLE horario_atendimento (
    id               BIGSERIAL    PRIMARY KEY,
    profissional_id  BIGINT       NOT NULL REFERENCES profissional (id) ON DELETE CASCADE,
    dia_semana       VARCHAR(10)  NOT NULL,
    inicio           TIME         NOT NULL,
    fim              TIME         NOT NULL,
    CONSTRAINT ck_horario_intervalo CHECK (inicio < fim)
);

CREATE INDEX idx_horario_profissional ON horario_atendimento (profissional_id);

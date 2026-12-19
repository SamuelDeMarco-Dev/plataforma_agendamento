-- Agendamentos (issue #16).
CREATE TABLE agendamento (
    id               BIGSERIAL    PRIMARY KEY,
    cliente_id       BIGINT       NOT NULL REFERENCES cliente (id),
    profissional_id  BIGINT       NOT NULL REFERENCES profissional (id),
    servico_id       BIGINT       NOT NULL REFERENCES servico (id),
    inicio           TIMESTAMP    NOT NULL,
    fim              TIMESTAMP    NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    CONSTRAINT ck_agendamento_intervalo CHECK (inicio < fim)
);

CREATE INDEX idx_agendamento_profissional_inicio ON agendamento (profissional_id, inicio);

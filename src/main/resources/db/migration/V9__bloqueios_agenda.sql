-- Bloqueios de agenda para folgas, feriados e férias (issue #29).
-- profissional_id NULL indica bloqueio geral (afeta todos os profissionais).
CREATE TABLE bloqueio_agenda (
    id               BIGSERIAL     PRIMARY KEY,
    profissional_id  BIGINT        REFERENCES profissional (id) ON DELETE CASCADE,
    inicio           TIMESTAMP     NOT NULL,
    fim              TIMESTAMP     NOT NULL,
    motivo           VARCHAR(200)  NOT NULL,
    CONSTRAINT ck_bloqueio_agenda_intervalo CHECK (inicio < fim)
);

CREATE INDEX idx_bloqueio_agenda_profissional_inicio ON bloqueio_agenda (profissional_id, inicio);
CREATE INDEX idx_bloqueio_agenda_inicio_fim ON bloqueio_agenda (inicio, fim);

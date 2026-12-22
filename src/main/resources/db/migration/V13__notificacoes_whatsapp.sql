-- Notificações por WhatsApp (issue #90): textos editáveis e registro de envios.
ALTER TABLE estabelecimento ADD COLUMN msg_confirmacao VARCHAR(1000);
ALTER TABLE estabelecimento ADD COLUMN msg_lembrete VARCHAR(1000);

CREATE TABLE notificacao_whatsapp (
    id             BIGSERIAL    PRIMARY KEY,
    agendamento_id BIGINT       NOT NULL REFERENCES agendamento (id) ON DELETE CASCADE,
    tipo           VARCHAR(20)  NOT NULL,
    enviada_em     TIMESTAMP    NOT NULL,
    CONSTRAINT uk_notificacao_agendamento_tipo UNIQUE (agendamento_id, tipo)
);

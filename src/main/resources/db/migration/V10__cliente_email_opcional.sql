-- E-mail do cliente passa a ser opcional para agendamento público por WhatsApp (issue #32).
ALTER TABLE cliente ALTER COLUMN email DROP NOT NULL;

CREATE INDEX idx_cliente_telefone ON cliente (telefone);

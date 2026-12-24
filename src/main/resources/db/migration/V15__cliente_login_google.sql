-- Login do cliente com Google em /agendar (issue #104): subject do Google (e-mail já existe em cliente).
ALTER TABLE cliente ADD COLUMN google_subject VARCHAR(64);
ALTER TABLE cliente ADD CONSTRAINT uk_cliente_google_subject UNIQUE (google_subject);

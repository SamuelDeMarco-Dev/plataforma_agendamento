-- Dono do estabelecimento (issue #72): marca o dono e guarda as configurações do estabelecimento.
ALTER TABLE usuario ADD COLUMN dono BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE estabelecimento (
    id BIGINT PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    descricao VARCHAR(500),
    endereco VARCHAR(200),
    whatsapp VARCHAR(20),
    logo_url VARCHAR(500),
    fuso_horario VARCHAR(60) NOT NULL
);

INSERT INTO estabelecimento (id, nome, fuso_horario) VALUES (1, 'Agenda', 'America/Sao_Paulo');

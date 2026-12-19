-- Login com Google SSO (issue #28): remove a senha e guarda o nome vindo do Google.
ALTER TABLE usuario DROP COLUMN senha_hash;
ALTER TABLE usuario ADD COLUMN nome VARCHAR(160);

-- Pessoa (Cliente/Profissional) passa a ter telefone/WhatsApp; opcional para profissionais.
ALTER TABLE profissional ADD COLUMN telefone VARCHAR(20);

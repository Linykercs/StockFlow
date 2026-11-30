-- Guarda o passo (janela de 30s) do último código do autenticador aceito.
-- Um código só vale uma vez: quem capturar o código usado não consegue reaproveitar.
ALTER TABLE usuarios ADD COLUMN mfa_ultimo_passo BIGINT;

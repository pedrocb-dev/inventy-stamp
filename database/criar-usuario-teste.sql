-- Cria o usuário que o aplicativo usa para entrar no banco de TESTE (só neste computador).
-- Rode depois do criar-banco-teste.sql:
--   sudo mysql < database/criar-usuario-teste.sql
-- Pode rodar de novo sem problema: se o usuário já existir, só redefine a senha e as permissões.

CREATE USER IF NOT EXISTS 'inventy_teste'@'localhost' IDENTIFIED BY 'teste1234';
ALTER USER 'inventy_teste'@'localhost' IDENTIFIED BY 'teste1234';
GRANT ALL PRIVILEGES ON inventy_stamp_teste.* TO 'inventy_teste'@'localhost';
FLUSH PRIVILEGES;

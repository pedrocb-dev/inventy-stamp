-- =====================================================================
-- Inventy Stamp App - 4: usuário SOMENTE LEITURA da página web de demandas
--
-- O servidor web (com.inventystamp.web.ServidorWeb) usa este usuário, e
-- NUNCA o usuário do app desktop. Ele só pode:
--   - ler (SELECT) as colunas abaixo;
--   - conectar a partir do próprio computador servidor (localhost);
--   - abrir no máximo 5 conexões ao mesmo tempo.
-- Não pode inserir, alterar nem apagar nada, nem ver telefone, valores,
-- pagamento ou anotações.
--
-- Executar como ADMINISTRADOR do MySQL, no computador onde o MySQL roda:
--   Linux:   sudo mysql < database/04-usuario-web-demandas.sql
--   Windows: mysql -u root -p < database\04-usuario-web-demandas.sql
--
-- ANTES DE RODAR NO SERVIDOR DA LOJA, edite este arquivo:
--   1. Troque a senha de exemplo 'Exemplo-Web-Troque-2026' por uma senha
--      forte e só sua. Ela vai também em web.db.senha no config.properties.
--   2. Troque inventy_stamp_demo (2 vezes, nas linhas GRANT) pelo nome do
--      banco da loja.
-- =====================================================================

CREATE USER IF NOT EXISTS 'inventy_web'@'localhost'
    IDENTIFIED BY 'Exemplo-Web-Troque-2026'
    WITH MAX_USER_CONNECTIONS 5;

-- Demandas: só o necessário para listar e ligar ao pedido.
GRANT SELECT (id, pedido_id, destinatario, texto, criado_em)
    ON inventy_stamp_demo.demandas_pedido TO 'inventy_web'@'localhost';

-- Pedidos: só o nome do cliente e a data de entrega (e o id, para a ligação).
GRANT SELECT (id, cliente_nome, data_entrega)
    ON inventy_stamp_demo.pedidos TO 'inventy_web'@'localhost';

-- Confere o que foi liberado (deve mostrar só USAGE e os dois SELECT acima).
SHOW GRANTS FOR 'inventy_web'@'localhost';

-- ---------------------------------------------------------------------
-- Para remover o usuário (ao desativar a página web):
--   DROP USER 'inventy_web'@'localhost';
-- Para trocar a senha depois:
--   ALTER USER 'inventy_web'@'localhost' IDENTIFIED BY 'nova-senha-forte';
-- ---------------------------------------------------------------------

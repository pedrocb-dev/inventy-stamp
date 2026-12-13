-- Inventy Stamp 1.2.0
-- O aplicativo aplica isto sozinho ao abrir (util/MigracaoDB), se o usuário do banco tiver
-- permissão de ALTER. Se não tiver, rode manualmente com um usuário administrador, uma vez em
-- cada banco (loja e teste), depois da migracao-1.1.0.sql.

ALTER TABLE pedidos ADD COLUMN no_cesto BOOLEAN NOT NULL DEFAULT FALSE; -- botão "Pedido no Cesto"

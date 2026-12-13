-- Inventy Stamp 1.1.0
-- O aplicativo aplica isto sozinho ao abrir (util/MigracaoDB), se o usuário do banco tiver
-- permissão de ALTER. Se não tiver, rode este script manualmente com um usuário administrador,
-- uma vez em cada banco (loja e teste). Rodar de novo dá erro "Duplicate column": é inofensivo.

ALTER TABLE pedidos ADD COLUMN o_que_falta TEXT NULL;      -- campo "O que falta?" dos pedidos atrasados
ALTER TABLE pedidos ADD COLUMN concluido_em DATETIME NULL; -- quando o pedido foi entregue (estatísticas)

package com.inventystamp.util;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Cria no banco as colunas que versões novas do aplicativo precisam, se ainda não existirem.
 * Roda na abertura do aplicativo. O mesmo SQL está em database/migracao-1.1.0.sql para quem
 * preferir aplicar manualmente (um arquivo por versão: migracao-1.1.0.sql, migracao-1.2.0.sql...).
 */
public final class MigracaoDB {

    private record Coluna(String tabela, String nome, String definicao) {}

    private static final List<Coluna> COLUNAS = List.of(
            new Coluna("pedidos", "o_que_falta", "TEXT NULL"),
            new Coluna("pedidos", "concluido_em", "DATETIME NULL"),
            new Coluna("pedidos", "no_cesto", "BOOLEAN NOT NULL DEFAULT FALSE")
    );

    private MigracaoDB() {}

    /** Retorna a lista de problemas encontrados (vazia se deu tudo certo). */
    public static List<String> executar() {
        List<String> problemas = new ArrayList<>();
        try (Connection conn = ConexaoDB.getConexao()) {
            for (Coluna c : COLUNAS) {
                if (existe(conn, c)) continue;
                String ddl = "ALTER TABLE " + c.tabela() + " ADD COLUMN " + c.nome() + " " + c.definicao();
                try (Statement st = conn.createStatement()) {
                    st.executeUpdate(ddl);
                    System.out.println("Migração aplicada: " + ddl);
                } catch (SQLException e) {
                    problemas.add("Não foi possível criar a coluna " + c.tabela() + "." + c.nome() + ": " + e.getMessage());
                }
            }
        } catch (SQLException e) {
            problemas.add("Não foi possível conectar ao banco: " + e.getMessage());
        }
        return problemas;
    }

    private static boolean existe(Connection conn, Coluna c) throws SQLException {
        String sql = "SELECT COUNT(*) FROM information_schema.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.tabela());
            ps.setString(2, c.nome());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }
}

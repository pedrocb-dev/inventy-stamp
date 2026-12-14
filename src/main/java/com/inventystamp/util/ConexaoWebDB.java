package com.inventystamp.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Conexões do servidor web de demandas (programa separado do app desktop).
 *
 * Usa um usuário MySQL PRÓPRIO, somente leitura, configurado nas chaves
 * web.db.url, web.db.usuario e web.db.senha do config.properties. Nunca usa
 * as chaves db.* do app desktop nem o banco alternativo.
 *
 * Além da permissão restrita no MySQL (só SELECT em algumas colunas), a
 * conexão é marcada como somente leitura.
 */
public final class ConexaoWebDB {

    private static final int TIMEOUT_SEGUNDOS = 5;

    private ConexaoWebDB() {
    }

    public static Connection getConexao() throws SQLException {
        String url = Configuracao.get("web.db.url");
        if (url == null) {
            throw new SQLException("web.db.url não configurado.");
        }
        DriverManager.setLoginTimeout(TIMEOUT_SEGUNDOS);
        Connection conexao = DriverManager.getConnection(url,
                Configuracao.get("web.db.usuario", ""),
                Configuracao.get("web.db.senha", ""));
        try {
            conexao.setReadOnly(true);
        } catch (SQLException e) {
            conexao.close();
            throw e;
        }
        return conexao;
    }
}

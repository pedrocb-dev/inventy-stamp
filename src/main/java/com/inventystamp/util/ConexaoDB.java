package com.inventystamp.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Abre conexões com o banco configurado no config.properties (db.url, db.usuario, db.senha).
 * Se db.alternativo.url estiver preenchido e o banco principal não responder em
 * db.timeout.segundos, conecta no alternativo.
 */
public class ConexaoDB {

    public static Connection getConexao() throws SQLException {
        String url = Config.valor("db.url");
        if (url == null || url.isBlank()) {
            throw new SQLException("db.url não configurado. Verifique o config.properties.");
        }
        String urlAlternativa = Config.valor("db.alternativo.url");
        boolean temAlternativo = urlAlternativa != null && !urlAlternativa.isBlank();

        DriverManager.setLoginTimeout(Config.inteiro("db.timeout.segundos", temAlternativo ? 2 : 5));
        try {
            return DriverManager.getConnection(url, Config.valor("db.usuario", ""), Config.valor("db.senha", ""));
        } catch (SQLException e) {
            if (!temAlternativo) throw e;
            System.out.println("Banco principal não respondeu (" + e.getMessage() + "), usando o alternativo...");
            return DriverManager.getConnection(urlAlternativa,
                    Config.valor("db.alternativo.usuario", ""), Config.valor("db.alternativo.senha", ""));
        }
    }
}

package com.inventystamp.dao;

import com.inventystamp.model.DemandaPedido;
import com.inventystamp.util.ConexaoWebDB;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * Consultas (somente leitura) da página web de demandas.
 *
 * Lê apenas as colunas necessárias para a demanda: destinatário, texto e
 * data de criação da demanda, nome do cliente e data de entrega do pedido.
 * O usuário MySQL da web só tem SELECT nessas colunas (e nos ids usados na
 * junção e na ordenação); ver database/04-usuario-web-demandas.sql.
 *
 * Os erros NÃO são engolidos aqui: quem chama precisa diferenciar "sem
 * demandas" de "banco fora do ar".
 */
public class DemandaWebDAO {

    /** Limite de segurança para o tamanho da resposta. */
    private static final int LIMITE = 500;

    private static final String SQL_TODAS =
            "SELECT d.destinatario, d.texto, d.criado_em, p.cliente_nome, p.data_entrega "
            + "FROM demandas_pedido d "
            + "JOIN pedidos p ON p.id = d.pedido_id "
            + "ORDER BY p.data_entrega ASC, d.criado_em ASC, d.id ASC "
            + "LIMIT ?";

    private static final String SQL_POR_DESTINATARIO =
            "SELECT d.destinatario, d.texto, d.criado_em, p.cliente_nome, p.data_entrega "
            + "FROM demandas_pedido d "
            + "JOIN pedidos p ON p.id = d.pedido_id "
            + "WHERE d.destinatario = ? "
            + "ORDER BY p.data_entrega ASC, d.criado_em ASC, d.id ASC "
            + "LIMIT ?";

    /**
     * Lista as demandas, da entrega mais próxima para a mais distante.
     *
     * @param destinatario já validado contra a lista permitida; null = todos
     */
    public List<DemandaPedido> listar(String destinatario) throws SQLException {
        List<DemandaPedido> lista = new ArrayList<>();
        String sql = destinatario == null ? SQL_TODAS : SQL_POR_DESTINATARIO;

        try (Connection conn = ConexaoWebDB.getConexao();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            int i = 1;
            if (destinatario != null) {
                ps.setString(i++, destinatario);
            }
            ps.setInt(i, LIMITE);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapear(rs));
                }
            }
        }
        return lista;
    }

    /** Usado ao iniciar o servidor, só para avisar no console se o banco responde. */
    public void testarConexao() throws SQLException {
        try (Connection conn = ConexaoWebDB.getConexao();
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT d.id FROM demandas_pedido d JOIN pedidos p ON p.id = d.pedido_id LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
        }
    }

    private DemandaPedido mapear(ResultSet rs) throws SQLException {
        DemandaPedido d = new DemandaPedido();
        d.setDestinatario(rs.getString("destinatario"));
        d.setTexto(rs.getString("texto"));
        Timestamp criadoEm = rs.getTimestamp("criado_em");
        d.setCriadoEm(criadoEm != null ? criadoEm.toLocalDateTime() : null);
        d.setPedidoClienteNome(rs.getString("cliente_nome"));
        java.sql.Date entrega = rs.getDate("data_entrega");
        d.setPedidoDataEntrega(entrega != null ? entrega.toLocalDate() : null);
        return d;
    }
}

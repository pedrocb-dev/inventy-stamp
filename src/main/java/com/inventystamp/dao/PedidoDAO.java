package com.inventystamp.dao;

import com.inventystamp.model.*;
import com.inventystamp.util.ConexaoDB;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PedidoDAO {

    /** Colunas que podem ser alteradas individualmente pelo card de pedido. */
    private static final Set<String> COLUNAS_EDITAVEIS = Set.of(
            "cliente_nome", "cliente_telefone", "anotacao", "tipo_personalizacao", "data_entrega",
            "valor", "valor_a_combinar", "status_pagamento", "resta", "atendente",
            "precisa_nf", "precisa_cupomfiscal", "o_que_falta", "situacao", "concluido_em", "no_cesto"
    );

    public List<Pedido> listarTodos() {
        List<Pedido> pedidos = new ArrayList<>();
        String sql = "SELECT * FROM pedidos ORDER BY data_entrega ASC";

        try (Connection conn = ConexaoDB.getConexao();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            Set<String> colunas = colunasDoResultado(rs);
            while (rs.next()) {
                pedidos.add(mapear(rs, colunas));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return pedidos;
    }

    public void salvar(Pedido p) {
        // dtf_montado continua existindo no banco, mas não é mais usado pelo aplicativo.
        String sql = "INSERT INTO pedidos (cliente_nome, cliente_telefone, anotacao, tipo_personalizacao, " +
                "data_confirmacao, data_entrega, valor, status_pagamento, situacao, resta, precisa_nf, dtf_montado, atendente, precisa_cupomfiscal, valor_a_combinar) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, FALSE, ?, ?, ?)";

        try (Connection conn = ConexaoDB.getConexao();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, p.getClienteNome());
            ps.setString(2, p.getClienteTelefone());
            ps.setString(3, p.getAnotacao());
            ps.setString(4, p.getTipoPersonalizacao().name());
            ps.setDate(5, Date.valueOf(p.getDataConfirmacao()));
            ps.setDate(6, Date.valueOf(p.getDataEntrega()));
            ps.setBigDecimal(7, p.getValor());
            ps.setString(8, p.getStatusPagamento().name());
            ps.setString(9, p.getSituacao().name());
            ps.setBigDecimal(10, p.getResta());
            ps.setBoolean(11, p.isPrecisaNf());
            ps.setString(12, p.getAtendente());
            ps.setBoolean(13, p.isPrecisaNotinha());
            ps.setBoolean(14, p.isValorACombinar());
            ps.executeUpdate();

            ResultSet rs = ps.getGeneratedKeys();
            if (rs.next()) p.setId(rs.getInt(1));

        } catch (SQLException e) {
            System.out.println("ERRO ao salvar pedido: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Atualiza só as colunas informadas. Assim, uma edição feita no card não sobrescreve
     * alterações feitas por outro computador nos demais campos do pedido.
     * Valores aceitos: String, BigDecimal, Boolean, LocalDate, LocalDateTime, enum ou null.
     *
     * @return true se gravou no banco.
     */
    public boolean atualizarCampos(int id, Map<String, Object> campos) {
        if (campos.isEmpty()) return true;
        StringBuilder sql = new StringBuilder("UPDATE pedidos SET ");
        int i = 0;
        for (String coluna : campos.keySet()) {
            if (!COLUNAS_EDITAVEIS.contains(coluna)) {
                throw new IllegalArgumentException("Coluna não editável: " + coluna);
            }
            if (i++ > 0) sql.append(", ");
            sql.append(coluna).append("=?");
        }
        sql.append(" WHERE id=?");

        try (Connection conn = ConexaoDB.getConexao();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {

            int indice = 1;
            for (Object valor : campos.values()) {
                definirParametro(ps, indice++, valor);
            }
            ps.setInt(indice, id);
            ps.executeUpdate();
            return true;

        } catch (SQLException e) {
            System.out.println("ERRO ao atualizar pedido " + id + ": " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    public void deletar(int id) {
        String sql = "DELETE FROM pedidos WHERE id=?";

        try (Connection conn = ConexaoDB.getConexao();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, id);
            ps.executeUpdate();

        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    private void definirParametro(PreparedStatement ps, int indice, Object valor) throws SQLException {
        if (valor == null) ps.setNull(indice, Types.NULL);
        else if (valor instanceof String s) ps.setString(indice, s);
        else if (valor instanceof BigDecimal b) ps.setBigDecimal(indice, b);
        else if (valor instanceof Boolean b) ps.setBoolean(indice, b);
        else if (valor instanceof LocalDate d) ps.setDate(indice, Date.valueOf(d));
        else if (valor instanceof LocalDateTime dt) ps.setTimestamp(indice, Timestamp.valueOf(dt));
        else if (valor instanceof Enum<?> en) ps.setString(indice, en.name());
        else throw new IllegalArgumentException("Tipo não suportado: " + valor.getClass());
    }

    private Set<String> colunasDoResultado(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        Set<String> colunas = new java.util.HashSet<>();
        for (int i = 1; i <= meta.getColumnCount(); i++) {
            colunas.add(meta.getColumnLabel(i).toLowerCase());
        }
        return colunas;
    }

    private Pedido mapear(ResultSet rs, Set<String> colunas) throws SQLException {
        Pedido p = new Pedido();
        p.setId(rs.getInt("id"));
        p.setClienteNome(rs.getString("cliente_nome"));
        p.setClienteTelefone(rs.getString("cliente_telefone"));
        p.setAnotacao(rs.getString("anotacao"));
        p.setTipoPersonalizacao(TipoPersonalizacao.valueOf(rs.getString("tipo_personalizacao")));
        p.setDataConfirmacao(rs.getDate("data_confirmacao").toLocalDate());
        p.setDataEntrega(rs.getDate("data_entrega").toLocalDate());
        p.setValor(rs.getBigDecimal("valor"));
        p.setStatusPagamento(StatusPagamento.valueOf(rs.getString("status_pagamento")));
        p.setSituacao(SituacaoPedido.valueOf(rs.getString("situacao")));
        p.setFotoConclusao(rs.getString("foto_conclusao"));
        p.setResta(rs.getBigDecimal("resta"));
        p.setPrecisaNf(rs.getBoolean("precisa_nf"));
        p.setAtendente(rs.getString("atendente"));
        p.setPrecisaNotinha(rs.getBoolean("precisa_cupomfiscal"));
        p.setValorACombinar(rs.getBoolean("valor_a_combinar"));
        p.setCriadoEm(rs.getTimestamp("criado_em").toLocalDateTime());
        // Colunas criadas pela MigracaoDB (1.1.0): se a migração ainda não rodou, seguem vazias.
        if (colunas.contains("o_que_falta")) p.setOQueFalta(rs.getString("o_que_falta"));
        if (colunas.contains("no_cesto")) p.setNoCesto(rs.getBoolean("no_cesto"));
        if (colunas.contains("concluido_em")) {
            Timestamp concluido = rs.getTimestamp("concluido_em");
            if (concluido != null) p.setConcluidoEm(concluido.toLocalDateTime());
        }
        return p;
    }
}

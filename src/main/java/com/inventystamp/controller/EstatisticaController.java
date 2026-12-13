package com.inventystamp.controller;

import com.inventystamp.dao.EstatisticaDAO;
import com.inventystamp.dao.PedidoDAO;
import com.inventystamp.model.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class EstatisticaController {

    private final EstatisticaDAO estatisticaDAO = new EstatisticaDAO();
    private final PedidoDAO pedidoDAO = new PedidoDAO();

    /**
     * Números de um mês calculados a partir dos pedidos.
     *
     * @param pedidosNoMes       pedidos confirmados no mês (inclui os já entregues; cancelados são apagados)
     * @param entregues          pedidos marcados como entregues no mês
     * @param ticketMedio        valor médio dos pedidos entregues no mês (null se nenhum)
     * @param percentualNoPrazo  % dos entregues que saíram até a data de entrega (null se ainda não há dados)
     * @param porTipo            pedidos confirmados no mês por personalização (todos os tipos, mesmo com 0)
     * @param porAtendente       pedidos confirmados no mês por atendente
     */
    public record ResumoMes(int pedidosNoMes, int entregues, BigDecimal ticketMedio, Integer percentualNoPrazo,
                            Map<TipoPersonalizacao, Integer> porTipo, Map<String, Integer> porAtendente) {}

    public List<EstatisticasMes> listarEstatisticas() {
        return estatisticaDAO.listarTodos();
    }

    public List<Gasto> listarGastos(int estatisticaId) {
        return estatisticaDAO.listarGastos(estatisticaId);
    }

    public List<Pedido> listarPedidos() {
        return pedidoDAO.listarTodos();
    }

    public ResumoMes resumirMes(List<Pedido> pedidos, int ano, int mes) {
        YearMonth alvo = YearMonth.of(ano, mes);

        Map<TipoPersonalizacao, Integer> porTipo = new EnumMap<>(TipoPersonalizacao.class);
        for (TipoPersonalizacao t : TipoPersonalizacao.values()) porTipo.put(t, 0);
        Map<String, Integer> porAtendente = new TreeMap<>();

        int pedidosNoMes = 0, entregues = 0, entreguesComValor = 0, comDataDeEntrega = 0, noPrazo = 0;
        BigDecimal somaValores = BigDecimal.ZERO;

        for (Pedido p : pedidos) {
            if (p.getDataConfirmacao() != null && YearMonth.from(p.getDataConfirmacao()).equals(alvo)) {
                pedidosNoMes++;
                porTipo.merge(p.getTipoPersonalizacao(), 1, Integer::sum);
                String atendente = p.getAtendente() == null || p.getAtendente().isBlank() ? "Sem atendente" : p.getAtendente();
                porAtendente.merge(atendente, 1, Integer::sum);
            }

            if (p.getSituacao() != SituacaoPedido.PRONTO) continue;
            // Pedidos entregues antes da versão 1.1.0 não têm concluido_em: usa a data de entrega combinada.
            LocalDate diaEntregue = p.getConcluidoEm() != null ? p.getConcluidoEm().toLocalDate() : p.getDataEntrega();
            if (diaEntregue == null || !YearMonth.from(diaEntregue).equals(alvo)) continue;

            entregues++;
            if (p.getValor() != null) {
                somaValores = somaValores.add(p.getValor());
                entreguesComValor++;
            }
            if (p.getConcluidoEm() != null) {
                comDataDeEntrega++;
                if (!p.getConcluidoEm().toLocalDate().isAfter(p.getDataEntrega())) noPrazo++;
            }
        }

        BigDecimal ticketMedio = entreguesComValor == 0 ? null
                : somaValores.divide(BigDecimal.valueOf(entreguesComValor), 2, RoundingMode.HALF_UP);
        Integer percentualNoPrazo = comDataDeEntrega == 0 ? null : Math.round(100f * noPrazo / comDataDeEntrega);

        return new ResumoMes(pedidosNoMes, entregues, ticketMedio, percentualNoPrazo, porTipo, porAtendente);
    }

    public String adicionarGasto(int estatisticaId, String categoria, String textoValor) {
        if (categoria == null || categoria.isBlank() || textoValor == null || textoValor.isBlank()) {
            return null;
        }
        Gasto g = new Gasto();
        g.setEstatisticaId(estatisticaId);
        g.setCategoria(categoria.trim());
        try {
            g.setValor(new BigDecimal(textoValor.replace(",", ".")));
        } catch (Exception ex) {
            return null;
        }
        estatisticaDAO.adicionarGasto(g);
        return "ok";
    }

    public void removerGasto(int id) {
        estatisticaDAO.deletarGasto(id);
    }

    public BigDecimal calcularTotalGastos(List<Gasto> gastos) {
        return gastos.stream().map(Gasto::getValor).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal calcularLucroLiquido(BigDecimal lucroBruto, BigDecimal totalGastos) {
        return lucroBruto.subtract(totalGastos);
    }
}

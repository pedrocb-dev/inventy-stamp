package com.inventystamp.controller;

import com.inventystamp.dao.DemandaPedidoDAO;
import com.inventystamp.dao.EstatisticaDAO;
import com.inventystamp.dao.PedidoDAO;
import com.inventystamp.model.*;
import com.inventystamp.util.Texto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class PedidoController {

    private final PedidoDAO pedidoDAO = new PedidoDAO();
    private final DemandaPedidoDAO demandaPedidoDAO = new DemandaPedidoDAO();
    private final EstatisticaDAO estatisticaDAO = new EstatisticaDAO();

    public static class ResultadoSalvar {
        public final boolean sucesso;
        public final String mensagem;

        public ResultadoSalvar(boolean sucesso, String mensagem) {
            this.sucesso = sucesso;
            this.mensagem = mensagem;
        }
    }

    public ResultadoSalvar salvarPedido(
            String nome, String telefone, String anotacao,
            TipoPersonalizacao tipo, LocalDate dataConfirmacao, LocalDate dataEntrega,
            StatusPagamento statusPagamento, String textoValor, boolean valorACombinar, String textoResta,
            String atendente, String demandaTexto, String demandaDestinatario
    ) {
        if (nome == null || nome.isBlank() || tipo == null || dataEntrega == null || statusPagamento == null) {
            return new ResultadoSalvar(false, "⚠ Preencha todos os campos obrigatórios (*).");
        }

        Pedido p = new Pedido();
        p.setClienteNome(nome.trim());
        p.setClienteTelefone(telefone != null ? telefone.trim() : "");
        p.setAnotacao(anotacao != null ? anotacao.trim() : "");
        p.setTipoPersonalizacao(tipo);
        p.setDataConfirmacao(dataConfirmacao);
        p.setDataEntrega(dataEntrega);
        p.setStatusPagamento(statusPagamento);
        p.setSituacao(SituacaoPedido.PREPARANDO);
        p.setAtendente(atendente);
        p.setValorACombinar(valorACombinar);

        if (!valorACombinar) {
            try {
                p.setValor(Texto.paraValor(textoValor));
            } catch (NumberFormatException ex) {
                return new ResultadoSalvar(false, "⚠ Valor inválido. Use o formato: 65.00");
            }
        }

        try {
            if (statusPagamento == StatusPagamento.PARCIAL) p.setResta(Texto.paraValor(textoResta));
        } catch (NumberFormatException ex) {
            return new ResultadoSalvar(false, "⚠ Valor de 'Resta' inválido. Use o formato: 32.50");
        }

        pedidoDAO.salvar(p);

        if (demandaTexto != null && !demandaTexto.isBlank() && demandaDestinatario != null) {
            DemandaPedido demanda = new DemandaPedido();
            demanda.setPedidoId(p.getId());
            demanda.setDestinatario(demandaDestinatario);
            demanda.setTexto(demandaTexto.trim());
            demandaPedidoDAO.salvar(demanda);
        }

        return new ResultadoSalvar(true, "✅ Pedido salvo com sucesso!");
    }

    public String validarConclusao(Pedido p) {
        if (p.isValorACombinar() || p.getValor() == null || p.getValor().compareTo(BigDecimal.ZERO) == 0) {
            return "⚠ Informe o valor do pedido antes de concluir.";
        }
        return null;
    }

    public void concluirPedido(Pedido p) {
        LocalDateTime agora = LocalDateTime.now();
        Map<String, Object> campos = new LinkedHashMap<>();
        campos.put("situacao", SituacaoPedido.PRONTO);
        if (!pedidoDAO.atualizarCampos(p.getId(), campos)) return;
        p.setSituacao(SituacaoPedido.PRONTO);
        // Separado: se a coluna concluido_em ainda não existir, o pedido é concluído mesmo assim.
        if (gravar(p, "concluido_em", agora)) p.setConcluidoEm(agora);

        if (p.getValor() != null) {
            EstatisticasMes est = new EstatisticasMes();
            est.setAno(agora.getYear());
            est.setMes(agora.getMonthValue());
            est.setLucroBruto(p.getValor());
            est.setLucroBordado(BigDecimal.ZERO);
            est.setLucroDtf(BigDecimal.ZERO);
            est.setLucroSublimacao(BigDecimal.ZERO);
            est.setLucroSilkscreen(BigDecimal.ZERO);
            est.setLucroBrindes(BigDecimal.ZERO);

            switch (p.getTipoPersonalizacao()) {
                case BORDADO -> est.setLucroBordado(p.getValor());
                case DTF -> est.setLucroDtf(p.getValor());
                case SUBLIMACAO -> est.setLucroSublimacao(p.getValor());
                case SILKSCREEN -> est.setLucroSilkscreen(p.getValor());
                case BRINDES -> est.setLucroBrindes(p.getValor());
            }

            estatisticaDAO.salvarOuAtualizar(est);
        }
    }

    // ------------------------------------------------------------
    // Edição campo a campo (clicando nas informações do card)
    // ------------------------------------------------------------

    public String alterarCliente(Pedido p, String nome) {
        if (nome == null || nome.isBlank()) return "⚠ O nome do cliente não pode ficar vazio.";
        if (gravar(p, "cliente_nome", nome.trim())) p.setClienteNome(nome.trim());
        return null;
    }

    public void alterarTelefone(Pedido p, String telefone) {
        String t = telefone == null ? "" : telefone.trim();
        if (gravar(p, "cliente_telefone", t)) p.setClienteTelefone(t);
    }

    public void alterarAnotacao(Pedido p, String anotacao) {
        String a = anotacao == null ? "" : anotacao.trim();
        if (gravar(p, "anotacao", a)) p.setAnotacao(a);
    }

    public void alterarOQueFalta(Pedido p, String texto) {
        String t = texto == null || texto.isBlank() ? null : texto.trim();
        if (gravar(p, "o_que_falta", t)) p.setOQueFalta(t);
    }

    public void alterarTipo(Pedido p, TipoPersonalizacao tipo) {
        if (gravar(p, "tipo_personalizacao", tipo)) p.setTipoPersonalizacao(tipo);
    }

    public String alterarEntrega(Pedido p, LocalDate data) {
        if (data == null) return "⚠ Escolha uma data de entrega.";
        if (gravar(p, "data_entrega", data)) p.setDataEntrega(data);
        return null;
    }

    public void alterarAtendente(Pedido p, String atendente) {
        if (gravar(p, "atendente", atendente)) p.setAtendente(atendente);
    }

    /** Valor "a combinar" força o pagamento na retirada, como no formulário de atendimento. */
    public String alterarValor(Pedido p, String textoValor, boolean aCombinar) {
        Map<String, Object> campos = new LinkedHashMap<>();
        BigDecimal valor = null;
        if (!aCombinar) {
            try {
                valor = Texto.paraValor(textoValor);
            } catch (NumberFormatException ex) {
                return "⚠ Valor inválido. Use o formato: 65.00";
            }
            if (valor == null) return "⚠ Informe o valor ou marque \"A combinar\".";
        }
        campos.put("valor", valor);
        campos.put("valor_a_combinar", aCombinar);
        if (aCombinar) {
            campos.put("status_pagamento", StatusPagamento.PAGAR_NA_RETIRADA);
            campos.put("resta", null);
        }
        if (pedidoDAO.atualizarCampos(p.getId(), campos)) {
            p.setValor(valor);
            p.setValorACombinar(aCombinar);
            if (aCombinar) {
                p.setStatusPagamento(StatusPagamento.PAGAR_NA_RETIRADA);
                p.setResta(null);
            }
        }
        return null;
    }

    /** Resta só existe no pagamento PARCIAL; nos outros é apagado. */
    public String alterarPagamento(Pedido p, StatusPagamento status, String textoResta) {
        BigDecimal resta = null;
        if (status == StatusPagamento.PARCIAL) {
            try {
                resta = Texto.paraValor(textoResta);
            } catch (NumberFormatException ex) {
                return "⚠ Valor de 'Resta' inválido. Use o formato: 32.50";
            }
        }
        Map<String, Object> campos = new LinkedHashMap<>();
        campos.put("status_pagamento", status);
        campos.put("resta", resta);
        if (pedidoDAO.atualizarCampos(p.getId(), campos)) {
            p.setStatusPagamento(status);
            p.setResta(resta);
        }
        return null;
    }

    public void alternarNotinha(Pedido p) {
        boolean novo = !p.isPrecisaNotinha();
        if (gravar(p, "precisa_cupomfiscal", novo)) p.setPrecisaNotinha(novo);
    }

    public void alternarNoCesto(Pedido p) {
        boolean novo = !p.isNoCesto();
        if (gravar(p, "no_cesto", novo)) p.setNoCesto(novo);
    }

    public void alternarNotaFiscal(Pedido p) {
        boolean novo = !p.isPrecisaNf();
        if (gravar(p, "precisa_nf", novo)) p.setPrecisaNf(novo);
    }

    /** Cancela o pedido: apaga antes as demandas dele, para não ficarem órfãs nem travarem a exclusão. */
    public void removerPedido(int id) {
        demandaPedidoDAO.deletarPorPedido(id);
        pedidoDAO.deletar(id);
    }

    public List<Pedido> listarPedidos() {
        return pedidoDAO.listarTodos();
    }

    private boolean gravar(Pedido p, String coluna, Object valor) {
        Map<String, Object> campos = new LinkedHashMap<>();
        campos.put(coluna, valor);
        return pedidoDAO.atualizarCampos(p.getId(), campos);
    }
}

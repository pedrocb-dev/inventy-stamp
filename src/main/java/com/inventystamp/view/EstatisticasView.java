package com.inventystamp.view;

import com.inventystamp.controller.EstatisticaController;
import com.inventystamp.model.EstatisticasMes;
import com.inventystamp.model.Gasto;
import com.inventystamp.model.Pedido;
import com.inventystamp.model.TipoPersonalizacao;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class EstatisticasView {

    private static final Locale PT_BR = new Locale("pt", "BR");

    /** Cor de barras com uma série só (gráficos de contagem). */
    private static final String COR_BARRA = "#257de0";

    /**
     * Cor fixa de cada personalização no gráfico de pizza: a cor acompanha o tipo, não a posição,
     * então um tipo sem lucro no mês não faz os outros trocarem de cor.
     * Paleta validada para daltonismo (ordem categórica de referência).
     */
    private static final Map<String, String> COR_PERSONALIZACAO = new LinkedHashMap<>();
    static {
        COR_PERSONALIZACAO.put("Bordado", "#257de0");
        COR_PERSONALIZACAO.put("DTF", "#f47230");
        COR_PERSONALIZACAO.put("Sublimação", "#00b894");
        COR_PERSONALIZACAO.put("Silkscreen", "#f2a600");
        COR_PERSONALIZACAO.put("Brindes", "#ee7fac");
    }

    private static final String ESTILO_BLOCO = "-fx-background-color: #f8f9fa; -fx-background-radius: 10; " +
            "-fx-border-color: #dcdde1; -fx-border-radius: 10;";
    private static final String ESTILO_TITULO_BLOCO = "-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;";

    private final EstatisticaController estatisticaController = new EstatisticaController();
    private VBox root;
    private List<EstatisticasMes> estatisticas;
    private List<Pedido> pedidos;
    private int indiceAtual = 0;
    private VBox cardAtual;

    public EstatisticasView() {
        construir();
    }

    private void construir() {
        root = new VBox(20);
        root.setPadding(new Insets(30));
        root.setStyle("-fx-background-color: #e8eaed;");

        Label titulo = new Label("📊 Estatísticas");
        titulo.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        estatisticas = estatisticaController.listarEstatisticas();
        pedidos = estatisticaController.listarPedidos();

        if (estatisticas.isEmpty()) {
            Label vazio = new Label("Nenhuma estatística disponível ainda.\nConclua um pedido para começar.");
            vazio.setStyle("-fx-font-size: 14px; -fx-text-fill: #7f8c8d; -fx-text-alignment: center;");
            vazio.setWrapText(true);
            root.getChildren().addAll(titulo, vazio);
            return;
        }

        indiceAtual = estatisticas.size() - 1;

        Button btnAnterior = new Button("◀ Anterior");
        btnAnterior.setStyle(
                "-fx-background-color: #3498db; -fx-text-fill: white; " +
                        "-fx-background-radius: 6; -fx-font-size: 13px;"
        );

        Button btnProximo = new Button("Próximo ▶");
        btnProximo.setStyle(
                "-fx-background-color: #3498db; -fx-text-fill: white; " +
                        "-fx-background-radius: 6; -fx-font-size: 13px;"
        );

        Label lblMesAtual = new Label();
        lblMesAtual.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        HBox navegacao = new HBox(16, btnAnterior, lblMesAtual, btnProximo);
        navegacao.setAlignment(Pos.CENTER);

        cardAtual = new VBox();

        ScrollPane scroll = new ScrollPane(cardAtual);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        btnAnterior.setOnAction(e -> {
            if (indiceAtual > 0) {
                indiceAtual--;
                atualizarCard(lblMesAtual);
            }
        });

        btnProximo.setOnAction(e -> {
            if (indiceAtual < estatisticas.size() - 1) {
                indiceAtual++;
                atualizarCard(lblMesAtual);
            }
        });

        atualizarCard(lblMesAtual);

        root.getChildren().addAll(titulo, navegacao, scroll);
    }

    private void atualizarCard(Label lblMesAtual) {
        EstatisticasMes e = estatisticas.get(indiceAtual);
        EstatisticaController.ResumoMes resumo = estatisticaController.resumirMes(pedidos, e.getAno(), e.getMes());

        String nomeMes = Month.of(e.getMes()).getDisplayName(TextStyle.FULL, PT_BR);
        nomeMes = nomeMes.substring(0, 1).toUpperCase() + nomeMes.substring(1);
        lblMesAtual.setText(nomeMes + " / " + e.getAno());

        cardAtual.getChildren().clear();
        cardAtual.setSpacing(20);
        cardAtual.setPadding(new Insets(20));
        cardAtual.setStyle(
                "-fx-background-color: white; -fx-background-radius: 10; " +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 10, 0, 0, 3);"
        );

        // ---------- Números do mês ----------
        FlowPane numeros = new FlowPane(16, 16);
        numeros.getChildren().addAll(
                criarIndicador("Pedidos no mês", String.valueOf(resumo.pedidosNoMes()),
                        "confirmados em " + nomeMes.toLowerCase()),
                criarIndicador("Pedidos entregues", String.valueOf(resumo.entregues()),
                        "marcados como entregues no mês"),
                criarIndicador("Ticket médio",
                        resumo.ticketMedio() != null ? moeda(resumo.ticketMedio()) : "—",
                        "valor médio dos entregues"),
                criarIndicador("Entregues no prazo",
                        resumo.percentualNoPrazo() != null ? resumo.percentualNoPrazo() + "%" : "—",
                        resumo.percentualNoPrazo() != null ? "até a data combinada" : "sem dados ainda (a partir da 1.1.0)")
        );

        // ---------- Evolução do lucro bruto ----------
        Label lblGraficoLinha = new Label("📈 Evolução do Lucro Bruto");
        lblGraficoLinha.setStyle(ESTILO_TITULO_BLOCO);

        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("R$");

        LineChart<String, Number> lineChart = new LineChart<>(xAxis, yAxis);
        lineChart.setTitle("");
        lineChart.setLegendVisible(false);
        lineChart.setPrefHeight(250);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (EstatisticasMes est : estatisticas) {
            String mes = Month.of(est.getMes()).getDisplayName(TextStyle.SHORT, PT_BR);
            series.getData().add(new XYChart.Data<>(mes + "/" + est.getAno(), est.getLucroBruto()));
        }
        lineChart.getData().add(series);
        instalarTooltips(lineChart, true);

        // ---------- Gráficos do mês ----------
        PieChart graficoPersonalizacao = new PieChart();
        graficoPersonalizacao.setLegendVisible(true);
        graficoPersonalizacao.setLabelsVisible(true);
        adicionarFatiaLucro(graficoPersonalizacao, "Bordado", e.getLucroBordado());
        adicionarFatiaLucro(graficoPersonalizacao, "DTF", e.getLucroDtf());
        adicionarFatiaLucro(graficoPersonalizacao, "Sublimação", e.getLucroSublimacao());
        adicionarFatiaLucro(graficoPersonalizacao, "Silkscreen", e.getLucroSilkscreen());
        adicionarFatiaLucro(graficoPersonalizacao, "Brindes", e.getLucroBrindes());
        colorirPizza(graficoPersonalizacao);
        instalarTooltipsPizza(graficoPersonalizacao);

        Map<String, Integer> porTipo = new LinkedHashMap<>();
        for (Map.Entry<TipoPersonalizacao, Integer> en : resumo.porTipo().entrySet()) {
            porTipo.put(en.getKey().name(), en.getValue());
        }

        FlowPane graficos = new FlowPane(20, 20);
        graficos.getChildren().addAll(
                criarBloco("💰 Lucro por Personalização", graficoPersonalizacao),
                criarBloco("🎨 Pedidos por Personalização", criarGraficoContagem(porTipo, "Pedidos")),
                criarBloco("👩‍💼 Pedidos por Atendente", criarGraficoContagem(resumo.porAtendente(), "Pedidos"))
        );

        // ---------- Lucro e gastos ----------
        Label lblLucroBruto = new Label("💰 Lucro Bruto: " + moeda(e.getLucroBruto()));
        lblLucroBruto.setStyle("-fx-font-size: 15px; -fx-text-fill: #27ae60; -fx-font-weight: bold;");

        List<Gasto> gastos = estatisticaController.listarGastos(e.getId());
        BigDecimal totalGastos = estatisticaController.calcularTotalGastos(gastos);
        BigDecimal lucroLiquido = estatisticaController.calcularLucroLiquido(e.getLucroBruto(), totalGastos);

        Label lblLucroLiquido = new Label("💵 Lucro Líquido: " + moeda(lucroLiquido));
        lblLucroLiquido.setStyle("-fx-font-size: 15px; -fx-text-fill: #2980b9; -fx-font-weight: bold;");

        Label lblTotalGastos = new Label("💸 Total de Gastos: " + moeda(totalGastos));
        lblTotalGastos.setStyle("-fx-font-size: 15px; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");

        Button btnAdicionarGasto = new Button("➕ Adicionar Gasto");
        btnAdicionarGasto.setStyle(
                "-fx-background-color: #e67e22; -fx-text-fill: white; " +
                        "-fx-background-radius: 6; -fx-font-size: 13px;"
        );

        VBox listaGastos = new VBox(6);
        listaGastos.setPadding(new Insets(8, 0, 0, 0));
        atualizarListaGastos(listaGastos, gastos, e, lblLucroLiquido, lblTotalGastos);

        btnAdicionarGasto.setOnAction(ev -> abrirDialogGasto(e, lblLucroLiquido, lblTotalGastos, gastos, listaGastos));

        FlowPane rodape = new FlowPane(20, 10, lblLucroBruto, lblLucroLiquido, lblTotalGastos, btnAdicionarGasto);
        rodape.setAlignment(Pos.CENTER_LEFT);

        cardAtual.getChildren().addAll(
                numeros,
                new Separator(),
                lblGraficoLinha, lineChart,
                new Separator(),
                graficos,
                new Separator(),
                rodape, listaGastos
        );
    }

    /** Número de destaque do mês (sem gráfico: é um valor só). */
    private VBox criarIndicador(String titulo, String valor, String detalhe) {
        Label lblTitulo = new Label(titulo);
        lblTitulo.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #7f8c8d;");
        Label lblValor = new Label(valor);
        lblValor.setStyle("-fx-font-size: 30px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        Label lblDetalhe = new Label(detalhe);
        lblDetalhe.setStyle("-fx-font-size: 11px; -fx-text-fill: #95a5a6;");
        lblDetalhe.setWrapText(true);

        VBox box = new VBox(4, lblTitulo, lblValor, lblDetalhe);
        box.setPadding(new Insets(14, 18, 14, 18));
        box.setPrefWidth(220);
        box.setStyle(ESTILO_BLOCO);
        return box;
    }

    private VBox criarBloco(String titulo, Node grafico) {
        Label lbl = new Label(titulo);
        lbl.setStyle(ESTILO_TITULO_BLOCO);
        if (grafico instanceof Region r) {
            r.setPrefSize(460, 320);
            r.setMinSize(380, 280);
        }
        VBox bloco = new VBox(10, lbl, grafico);
        bloco.setPadding(new Insets(16));
        bloco.setStyle(ESTILO_BLOCO);
        return bloco;
    }

    /** Barras verticais de uma série só (uma cor, sem legenda), com eixo de números inteiros. */
    private BarChart<String, Number> criarGraficoContagem(Map<String, Integer> valores, String rotuloEixo) {
        CategoryAxis eixoX = new CategoryAxis();
        NumberAxis eixoY = new NumberAxis();
        eixoY.setLabel(rotuloEixo);
        eixoY.setMinorTickVisible(false);
        eixoY.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number n) {
                return n.doubleValue() == Math.rint(n.doubleValue()) ? String.valueOf(n.intValue()) : "";
            }

            @Override
            public Number fromString(String s) {
                return Integer.parseInt(s);
            }
        });

        BarChart<String, Number> grafico = new BarChart<>(eixoX, eixoY);
        grafico.setLegendVisible(false);
        grafico.setAnimated(false);
        grafico.setCategoryGap(24);
        grafico.setVerticalGridLinesVisible(false);

        XYChart.Series<String, Number> serie = new XYChart.Series<>();
        valores.forEach((nome, qtd) -> serie.getData().add(new XYChart.Data<>(nome, qtd)));
        grafico.getData().add(serie);

        for (XYChart.Data<String, Number> d : serie.getData()) {
            if (d.getNode() != null) {
                d.getNode().setStyle("-fx-bar-fill: " + COR_BARRA + "; -fx-background-radius: 4 4 0 0;");
            }
        }
        instalarTooltips(grafico, false);
        return grafico;
    }

    private void abrirDialogGasto(EstatisticasMes e, Label lblLucroLiquido, Label lblTotalGastos,
                                  List<Gasto> gastos, VBox listaGastos) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Adicionar Gasto");
        if (root.getScene() != null) dialog.initOwner(root.getScene().getWindow());

        TextField tfCategoria = new TextField();
        tfCategoria.setPromptText("Ex: Aluguel, Imposto, Alimentação...");
        tfCategoria.setPrefWidth(250);

        TextField tfValor = new TextField();
        tfValor.setPromptText("Ex: 150.00");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));
        grid.add(new Label("Categoria:"), 0, 0); grid.add(tfCategoria, 1, 0);
        grid.add(new Label("Valor (R$):"), 0, 1); grid.add(tfValor, 1, 1);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn != ButtonType.OK) return;

            String resultado = estatisticaController.adicionarGasto(e.getId(), tfCategoria.getText(), tfValor.getText());
            if (resultado == null) return;

            List<Gasto> gastosAtualizados = estatisticaController.listarGastos(e.getId());
            gastos.clear();
            gastos.addAll(gastosAtualizados);

            atualizarTotais(e, gastos, lblLucroLiquido, lblTotalGastos);
            atualizarListaGastos(listaGastos, gastos, e, lblLucroLiquido, lblTotalGastos);
        });
    }

    private void atualizarTotais(EstatisticasMes e, List<Gasto> gastos, Label lblLucroLiquido, Label lblTotalGastos) {
        BigDecimal totalGastos = estatisticaController.calcularTotalGastos(gastos);
        BigDecimal lucroLiquido = estatisticaController.calcularLucroLiquido(e.getLucroBruto(), totalGastos);
        lblLucroLiquido.setText("💵 Lucro Líquido: " + moeda(lucroLiquido));
        lblTotalGastos.setText("💸 Total de Gastos: " + moeda(totalGastos));
    }

    private void atualizarListaGastos(VBox listaGastos, List<Gasto> gastos, EstatisticasMes e, Label lblLucroLiquido, Label lblTotalGastos) {
        listaGastos.getChildren().clear();

        if (gastos.isEmpty()) {
            Label vazio = new Label("Nenhum gasto registrado.");
            vazio.setStyle("-fx-font-size: 13px; -fx-text-fill: #7f8c8d;");
            listaGastos.getChildren().add(vazio);
            return;
        }

        Label lblTitulo = new Label("📋 Gastos:");
        lblTitulo.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        listaGastos.getChildren().add(lblTitulo);

        for (Gasto g : new java.util.ArrayList<>(gastos)) {
            HBox linha = new HBox(10);
            linha.setAlignment(Pos.CENTER_LEFT);

            Label lblGasto = new Label("• " + g.getCategoria() + ": " + moeda(g.getValor()));
            lblGasto.setStyle("-fx-font-size: 13px; -fx-text-fill: #e74c3c;");

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Button btnRemover = new Button("🗑");
            btnRemover.setStyle(
                    "-fx-background-color: #e74c3c; -fx-text-fill: white; " +
                            "-fx-background-radius: 4; -fx-font-size: 11px;"
            );
            btnRemover.setOnAction(ev -> {
                estatisticaController.removerGasto(g.getId());
                gastos.remove(g);
                atualizarTotais(e, gastos, lblLucroLiquido, lblTotalGastos);
                atualizarListaGastos(listaGastos, gastos, e, lblLucroLiquido, lblTotalGastos);
            });

            linha.getChildren().addAll(lblGasto, spacer, btnRemover);
            listaGastos.getChildren().add(linha);
        }
    }

    private void adicionarFatiaLucro(PieChart grafico, String nome, BigDecimal valor) {
        if (valor != null && valor.compareTo(BigDecimal.ZERO) > 0) {
            grafico.getData().add(new PieChart.Data(nome, valor.doubleValue()));
        }
    }

    /** Aplica a cor fixa de cada tipo nas fatias e nos símbolos da legenda. */
    private void colorirPizza(PieChart grafico) {
        for (PieChart.Data fatia : grafico.getData()) {
            String cor = COR_PERSONALIZACAO.get(fatia.getName());
            if (cor != null && fatia.getNode() != null) {
                fatia.getNode().setStyle("-fx-pie-color: " + cor + "; -fx-border-color: white; -fx-border-width: 2;");
            }
        }
        // A legenda só existe depois que o gráfico entra na tela.
        Platform.runLater(() -> {
            for (Node item : grafico.lookupAll(".chart-legend-item")) {
                if (item instanceof Label legenda && legenda.getGraphic() != null) {
                    String cor = COR_PERSONALIZACAO.get(legenda.getText());
                    if (cor != null) legenda.getGraphic().setStyle("-fx-pie-color: " + cor + "; -fx-background-color: " + cor + ";");
                }
            }
        });
    }

    private void instalarTooltipsPizza(PieChart grafico) {
        double total = grafico.getData().stream().mapToDouble(PieChart.Data::getPieValue).sum();
        Platform.runLater(() -> {
            for (PieChart.Data fatia : grafico.getData()) {
                if (fatia.getNode() != null) {
                    double porcentagem = fatia.getPieValue() / total * 100;
                    String texto = String.format("%s: R$ %.2f (%.1f%%)", fatia.getName(), fatia.getPieValue(), porcentagem);
                    Tooltip.install(fatia.getNode(), new Tooltip(texto));
                }
            }
        });
    }

    private void instalarTooltips(XYChart<String, Number> chart, boolean valorEmReais) {
        Platform.runLater(() -> {
            for (XYChart.Series<String, Number> serie : chart.getData()) {
                for (XYChart.Data<String, Number> data : serie.getData()) {
                    if (data.getNode() != null) {
                        String valor = valorEmReais
                                ? moeda(new BigDecimal(data.getYValue().toString()))
                                : data.getYValue().intValue() + " pedido(s)";
                        Tooltip.install(data.getNode(), new Tooltip(data.getXValue() + ": " + valor));
                    }
                }
            }
        });
    }

    private static String moeda(BigDecimal valor) {
        return "R$ " + valor.setScale(2, RoundingMode.HALF_UP);
    }

    public VBox getView() {
        return root;
    }
}

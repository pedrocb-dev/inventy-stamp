package com.inventystamp.view;

import com.inventystamp.controller.DemandaController;
import com.inventystamp.controller.PedidoController;
import com.inventystamp.model.*;
import com.inventystamp.util.Sistema;
import com.inventystamp.util.Texto;
import javafx.animation.FadeTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.*;
import javafx.util.Duration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;

public class PedidosView {

    /** Marca campos editados direto no card: o auto-refresh espera enquanto um deles está em foco. */
    private static final String EDICAO_NO_CARD = "inventy.edicaoNoCard";

    private final PedidoController pedidoController = new PedidoController();
    private final DemandaController demandaController = new DemandaController();

    private VBox root;
    private StackPane conteudoPaginas;
    private GridPane gridPedidos;
    private GridPane gridDemandas;
    private Button btnAbaPedidos, btnAbaDemandas;
    private final Map<FaixaPrazo, Label> legendaPrazos = new EnumMap<>(FaixaPrazo.class);
    private Label lblContadorDemandas;

    private String textoPesquisa = "";
    private String textoPesquisaDemanda = "";
    private final Set<TipoPersonalizacao> filtrosSelecionados = new HashSet<>();
    private boolean filtroNotinha = false;
    private boolean filtroNotaFiscal = false;
    private final Set<String> filtrosDemandaSelecionados = new HashSet<>();

    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Faixas de prazo de entrega, com a cor usada na barra do card e na legenda. */
    private enum FaixaPrazo {
        ATRASADO("#000000", "white", "fora do prazo", "Data de entrega já passou"),
        HOJE("#e74c3c", "white", "para hoje", "Entrega hoje"),
        PROXIMOS("#f39c12", "#2c3e50", "em 1 a 2 dias", "Entrega amanhã ou depois de amanhã"),
        FOLGA("#27ae60", "white", "com folga", "Entrega em 3 dias ou mais");

        final String cor;
        final String corTexto;
        final String descricao;
        final String dica;

        FaixaPrazo(String cor, String corTexto, String descricao, String dica) {
            this.cor = cor;
            this.corTexto = corTexto;
            this.descricao = descricao;
            this.dica = dica;
        }

        static FaixaPrazo de(LocalDate dataEntrega) {
            LocalDate hoje = LocalDate.now();
            if (dataEntrega.isBefore(hoje)) return ATRASADO;
            if (dataEntrega.isEqual(hoje)) return HOJE;
            if (!dataEntrega.isAfter(hoje.plusDays(2))) return PROXIMOS;
            return FOLGA;
        }
    }

    public PedidosView() {
        construir();
    }

    private void construir() {
        root = new VBox(15);
        root.setPadding(new Insets(20));
        root.setStyle("-fx-background-color: #e8eaed;");

        btnAbaPedidos = new Button("📋 Pedidos");
        btnAbaDemandas = new Button("📢 Demandas");

        lblContadorDemandas = new Label();
        lblContadorDemandas.setStyle(
                "-fx-font-size: 11px; -fx-text-fill: white; -fx-font-weight: bold; " +
                        "-fx-background-color: #e67e22; -fx-background-radius: 20; -fx-padding: 2 8 2 8;"
        );
        lblContadorDemandas.setVisible(false);
        lblContadorDemandas.setManaged(false);

        HBox abaDemandasBox = new HBox(6, btnAbaDemandas, lblContadorDemandas);
        abaDemandasBox.setAlignment(Pos.CENTER_LEFT);

        HBox abas = new HBox(10, btnAbaPedidos, abaDemandasBox);
        abas.setAlignment(Pos.CENTER_LEFT);

        conteudoPaginas = new StackPane();

        VBox paginaPedidos = construirPaginaPedidos();
        VBox paginaDemandas = construirPaginaDemandas();

        conteudoPaginas.getChildren().addAll(paginaPedidos, paginaDemandas);
        paginaDemandas.setVisible(false);
        paginaDemandas.setManaged(false);

        btnAbaPedidos.setOnAction(e -> {
            paginaPedidos.setVisible(true);
            paginaPedidos.setManaged(true);
            paginaDemandas.setVisible(false);
            paginaDemandas.setManaged(false);
            atualizarEstiloAbas(true);
        });

        btnAbaDemandas.setOnAction(e -> {
            paginaPedidos.setVisible(false);
            paginaPedidos.setManaged(false);
            paginaDemandas.setVisible(true);
            paginaDemandas.setManaged(true);
            atualizarEstiloAbas(false);
            carregarDemandas();
        });

        atualizarEstiloAbas(true);

        VBox.setVgrow(conteudoPaginas, Priority.ALWAYS);
        root.getChildren().addAll(abas, conteudoPaginas);

        carregarPedidos();
        carregarDemandas();

        javafx.animation.Timeline autoRefresh = new javafx.animation.Timeline();
        autoRefresh.getKeyFrames().add(new javafx.animation.KeyFrame(Duration.minutes(1), e -> {
            // Tela fechada (trocou de menu ou voltou ao início): para de atualizar.
            if (root.getScene() == null || root.getScene().getWindow() == null) {
                autoRefresh.stop();
                return;
            }
            // Não recria os cards enquanto alguém está digitando dentro de um deles.
            if (editandoNoCard()) return;
            carregarPedidos();
            carregarDemandas();
        }));
        autoRefresh.setCycleCount(javafx.animation.Timeline.INDEFINITE);
        autoRefresh.play();
    }

    private boolean editandoNoCard() {
        if (root.getScene() == null) return false;
        Node foco = root.getScene().getFocusOwner();
        return foco != null && foco.getProperties().containsKey(EDICAO_NO_CARD);
    }

    private void atualizarEstiloAbas(boolean pedidosAtiva) {
        String ativo = "-fx-background-color: #2980b9; -fx-text-fill: white; -fx-background-radius: 8 8 0 0; " +
                "-fx-font-size: 14px; -fx-font-weight: bold; -fx-padding: 8 20 8 20;";
        String inativo = "-fx-background-color: #bdc3c7; -fx-text-fill: #2c3e50; -fx-background-radius: 8 8 0 0; " +
                "-fx-font-size: 14px; -fx-padding: 8 20 8 20;";
        btnAbaPedidos.setStyle(pedidosAtiva ? ativo : inativo);
        btnAbaDemandas.setStyle(pedidosAtiva ? inativo : ativo);
    }

    // ============================================================
    // PÁGINA 1 — PEDIDOS
    // ============================================================

    private VBox construirPaginaPedidos() {
        VBox pagina = new VBox(15);

        Label titulo = new Label("📋 Pedidos");
        titulo.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        HBox legenda = new HBox(8);
        legenda.setAlignment(Pos.CENTER_LEFT);
        for (FaixaPrazo faixa : FaixaPrazo.values()) {
            Label lbl = new Label();
            lbl.setStyle(
                    "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: " + faixa.corTexto + "; " +
                            "-fx-background-color: " + faixa.cor + "; -fx-background-radius: 20; -fx-padding: 6 14 6 14;"
            );
            Tooltip.install(lbl, new Tooltip(faixa.dica));
            legendaPrazos.put(faixa, lbl);
            legenda.getChildren().add(lbl);
        }

        HBox cabecalhoPedidos = new HBox(14, titulo, legenda);
        cabecalhoPedidos.setAlignment(Pos.CENTER_LEFT);

        Label lblFiltrarTitulo = new Label("Filtrar:");
        lblFiltrarTitulo.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: white;");

        Button btnFiltroTodos = new Button("Todos");
        btnFiltroTodos.setStyle(estiloChip(true));

        List<ToggleButton> chipsTipo = new ArrayList<>();
        for (TipoPersonalizacao tipo : TipoPersonalizacao.values()) {
            ToggleButton chip = criarChipFiltro(tipo.name());
            chip.setUserData(tipo);
            chipsTipo.add(chip);
        }

        ToggleButton chipNotinha = criarChipFiltro("🧾 Notinha");
        ToggleButton chipNotaFiscal = criarChipFiltro("📄 Nota Fiscal");

        Runnable atualizarTodos = () -> btnFiltroTodos.setStyle(estiloChip(
                filtrosSelecionados.isEmpty() && !filtroNotinha && !filtroNotaFiscal));

        for (ToggleButton chip : chipsTipo) {
            chip.setOnAction(e -> {
                TipoPersonalizacao tipoDoChip = (TipoPersonalizacao) chip.getUserData();
                if (chip.isSelected()) filtrosSelecionados.add(tipoDoChip);
                else filtrosSelecionados.remove(tipoDoChip);
                atualizarTodos.run();
                carregarPedidos();
            });
        }
        chipNotinha.setOnAction(e -> {
            filtroNotinha = chipNotinha.isSelected();
            atualizarTodos.run();
            carregarPedidos();
        });
        chipNotaFiscal.setOnAction(e -> {
            filtroNotaFiscal = chipNotaFiscal.isSelected();
            atualizarTodos.run();
            carregarPedidos();
        });

        btnFiltroTodos.setOnAction(e -> {
            filtrosSelecionados.clear();
            filtroNotinha = false;
            filtroNotaFiscal = false;
            for (ToggleButton chip : chipsTipo) chip.setSelected(false);
            chipNotinha.setSelected(false);
            chipNotaFiscal.setSelected(false);
            atualizarTodos.run();
            carregarPedidos();
        });

        Separator divisor = new Separator(javafx.geometry.Orientation.VERTICAL);
        divisor.setPrefHeight(24);

        FlowPane filtros = new FlowPane(8, 8);
        filtros.setAlignment(Pos.CENTER_LEFT);
        filtros.getChildren().add(lblFiltrarTitulo);
        filtros.getChildren().add(btnFiltroTodos);
        filtros.getChildren().addAll(chipsTipo);
        filtros.getChildren().addAll(divisor, chipNotinha, chipNotaFiscal);

        VBox compartimentoFiltros = new VBox(filtros);
        compartimentoFiltros.setPadding(new Insets(14));
        compartimentoFiltros.setStyle("-fx-background-color: #2980b9; -fx-background-radius: 10;");

        TextField tfPesquisa = new TextField();
        tfPesquisa.setPromptText("🔍 Pesquisar por nome, código, data ou anotação...");
        tfPesquisa.setPrefWidth(320);
        tfPesquisa.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 6; " +
                        "-fx-border-color: #dcdde1; -fx-border-radius: 6;"
        );
        tfPesquisa.textProperty().addListener((obs, oldVal, newVal) -> {
            textoPesquisa = Texto.normalizar(newVal);
            carregarPedidos();
        });

        VBox linhaFiltrosEPesquisa = new VBox(10, compartimentoFiltros, tfPesquisa);

        gridPedidos = new GridPane();
        gridPedidos.setHgap(12);
        gridPedidos.setVgap(12);
        gridPedidos.setPadding(new Insets(4));

        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(50);
        col1.setFillWidth(true);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(50);
        col2.setFillWidth(true);
        gridPedidos.getColumnConstraints().addAll(col1, col2);

        ScrollPane scroll = new ScrollPane(gridPedidos);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");

        pagina.getChildren().addAll(cabecalhoPedidos, linhaFiltrosEPesquisa, scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        return pagina;
    }

    private void carregarPedidos() {
        gridPedidos.getChildren().clear();

        List<Pedido> todosPedidosAtivos = pedidoController.listarPedidos().stream()
                .filter(p -> p.getSituacao() != SituacaoPedido.PRONTO)
                .toList();

        Map<FaixaPrazo, Long> contagem = new EnumMap<>(FaixaPrazo.class);
        for (Pedido p : todosPedidosAtivos) contagem.merge(FaixaPrazo.de(p.getDataEntrega()), 1L, Long::sum);
        for (FaixaPrazo faixa : FaixaPrazo.values()) {
            legendaPrazos.get(faixa).setText(contagem.getOrDefault(faixa, 0L) + " " + faixa.descricao);
        }

        List<Pedido> pedidos = todosPedidosAtivos.stream()
                .filter(p -> filtrosSelecionados.isEmpty() || filtrosSelecionados.contains(p.getTipoPersonalizacao()))
                .filter(p -> (!filtroNotinha && !filtroNotaFiscal)
                        || (filtroNotinha && p.isPrecisaNotinha())
                        || (filtroNotaFiscal && p.isPrecisaNf()))
                .filter(p -> textoPesquisa.isBlank() || textoDeBusca(p).contains(textoPesquisa))
                .sorted(Comparator.comparing(Pedido::getDataEntrega))
                .toList();

        if (pedidos.isEmpty()) {
            Label vazio = new Label("Nenhum pedido encontrado.");
            vazio.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 14px;");
            gridPedidos.add(vazio, 0, 0, 2, 1);
            return;
        }

        gridPedidos.getRowConstraints().clear();
        for (int i = 0; i < pedidos.size(); i++) {
            VBox card = criarCardPedido(pedidos.get(i));
            card.setMinHeight(220);
            GridPane.setValignment(card, javafx.geometry.VPos.TOP);
            gridPedidos.add(card, i % 2, i / 2);
        }
        for (int row = 0; row <= pedidos.size() / 2; row++) {
            RowConstraints rc = new RowConstraints();
            rc.setVgrow(Priority.NEVER);
            rc.setFillHeight(false);
            gridPedidos.getRowConstraints().add(rc);
        }
    }

    /** Tudo que a barra de busca encontra num pedido, já sem acentos e em minúsculas. */
    private String textoDeBusca(Pedido p) {
        StringJoiner sj = new StringJoiner(" | ");
        sj.add(nvl(p.getClienteNome()));
        sj.add(extrairCodigo(p.getClienteTelefone()));
        sj.add(nvl(p.getClienteTelefone()));
        sj.add(nvl(p.getAnotacao()));
        sj.add(nvl(p.getOQueFalta()));
        sj.add(p.getDataEntrega() != null ? p.getDataEntrega().format(fmt) : "");
        sj.add(p.getDataConfirmacao() != null ? p.getDataConfirmacao().format(fmt) : "");
        sj.add(nvl(p.getAtendente()));
        if (p.isPrecisaNf()) sj.add("nf nota fiscal");
        if (p.isPrecisaNotinha()) sj.add("notinha");
        if (p.isNoCesto()) sj.add("no cesto");
        return Texto.normalizar(sj.toString());
    }

    private VBox criarCardPedido(Pedido p) {
        VBox card = new VBox();
        card.setPadding(new Insets(14));
        card.setMaxWidth(Double.MAX_VALUE);
        card.setMaxHeight(Double.MAX_VALUE);
        card.setStyle(
                "-fx-background-color: white; -fx-background-radius: 8; " +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 6, 0, 0, 2);"
        );

        FaixaPrazo faixa = FaixaPrazo.de(p.getDataEntrega());

        HBox barra = new HBox();
        barra.setPrefHeight(6);
        barra.setMaxWidth(Double.MAX_VALUE);
        barra.setStyle("-fx-background-color: " + faixa.cor + "; -fx-background-radius: 4;");

        // ---------- Coluna esquerda: informações (clique para editar) ----------

        String codigo = extrairCodigo(p.getClienteTelefone());
        Label lblNome = new Label(p.getClienteNome() + (codigo.isEmpty() ? "" : " " + codigo));
        lblNome.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        lblNome.setWrapText(true);
        tornarEditavel(lblNome, "Clique para alterar o nome do cliente", () -> editarNome(p));

        Label lblTipo = new Label(p.getTipoPersonalizacao().name());
        lblTipo.setStyle(
                "-fx-background-color: #ecf0f1; -fx-padding: 2 8 2 8; " +
                        "-fx-background-radius: 10; -fx-font-size: 13px; -fx-text-fill: #7f8c8d;"
        );
        tornarEditavel(lblTipo, "Clique para alterar a personalização", () -> editarTipo(p));

        boolean temTelefone = p.getClienteTelefone() != null && !p.getClienteTelefone().isBlank();
        Label lblTelefone = new Label(temTelefone ? "📞 " + p.getClienteTelefone() : "📞 Adicionar telefone");
        lblTelefone.setStyle("-fx-font-size: 13px; -fx-text-fill: " + (temTelefone ? "#7f8c8d" : "#b2bec3") + ";");
        tornarEditavel(lblTelefone, "Clique para alterar o telefone", () -> editarTelefone(p));

        Label lblEntrega = new Label("📅 Entrega: " + p.getDataEntrega().format(fmt));
        lblEntrega.setStyle("-fx-font-size: 14px; -fx-text-fill: #7f8c8d;");
        lblEntrega.setWrapText(true);
        tornarEditavel(lblEntrega, "Clique para alterar a data de entrega", () -> editarEntrega(p));

        VBox infoValor = new VBox(2);
        Label lblValor;
        if (p.isValorACombinar()) {
            lblValor = new Label("💰 Valor a combinar");
            lblValor.setStyle("-fx-font-size: 14px; -fx-text-fill: #e67e22; -fx-font-weight: bold;");
        } else if (p.getValor() != null) {
            lblValor = new Label("💰 Valor: " + moeda(p.getValor()));
            lblValor.setStyle("-fx-font-size: 14px; -fx-text-fill: #2c3e50;");
        } else {
            lblValor = new Label("💰 Informar valor");
            lblValor.setStyle("-fx-font-size: 14px; -fx-text-fill: #b2bec3;");
        }
        tornarEditavel(lblValor, "Clique para alterar o valor", () -> editarValor(p));
        infoValor.getChildren().add(lblValor);

        if (p.getStatusPagamento() == StatusPagamento.PARCIAL) {
            Label lblResta = new Label("⚠ Resta: " + (p.getResta() != null ? moeda(p.getResta()) : "informar"));
            lblResta.setStyle("-fx-font-size: 14px; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
            tornarEditavel(lblResta, "Clique para alterar quanto falta pagar", () -> editarResta(p));
            infoValor.getChildren().add(lblResta);
        }

        Label lblPagamento = new Label("💳 " + p.getStatusPagamento().name());
        lblPagamento.setStyle("-fx-font-size: 13px; -fx-text-fill: #7f8c8d;");
        tornarEditavel(lblPagamento, "Clique para alterar o pagamento", () -> editarPagamento(p));

        boolean temAtendente = p.getAtendente() != null && !p.getAtendente().isBlank();
        Label lblAtendente = new Label(temAtendente ? "👩‍💼 Atendente: " + p.getAtendente() : "👩‍💼 Definir atendente");
        lblAtendente.setStyle("-fx-font-size: 13px; -fx-text-fill: " + (temAtendente ? "#7f8c8d" : "#b2bec3") + ";");
        tornarEditavel(lblAtendente, "Clique para alterar a atendente", () -> editarAtendente(p));

        VBox colunaEsquerda = new VBox(10, lblNome, lblTipo, lblTelefone, lblEntrega, infoValor, lblPagamento, lblAtendente);
        colunaEsquerda.setPrefWidth(140);
        colunaEsquerda.setMinWidth(0);
        HBox.setHgrow(colunaEsquerda, Priority.ALWAYS);

        // ---------- Coluna do meio: anotações e "O que falta?" ----------

        Label lblTituloAnotacao = criarTituloSecao("📝 Anotações", "#d5dbdb", "#2c3e50");

        boolean temAnotacao = p.getAnotacao() != null && !p.getAnotacao().isBlank();
        Label lblAnotacao = new Label(temAnotacao ? p.getAnotacao() : "Clique para adicionar anotações");
        lblAnotacao.setStyle("-fx-font-size: 13px; -fx-text-fill: " + (temAnotacao ? "#555" : "#b2bec3") + ";");
        lblAnotacao.setWrapText(true);
        lblAnotacao.setMaxWidth(200);
        tornarEditavel(lblAnotacao, "Clique para editar as anotações", () -> editarAnotacao(p));

        VBox colunaMeio = new VBox(6, lblTituloAnotacao, lblAnotacao);
        colunaMeio.setAlignment(Pos.TOP_CENTER);
        colunaMeio.setPrefWidth(240);
        colunaMeio.setMinWidth(0);
        HBox.setHgrow(colunaMeio, Priority.ALWAYS);

        if (faixa == FaixaPrazo.ATRASADO) {
            colunaMeio.getChildren().addAll(criarCampoOQueFalta(p));
        }

        // ---------- Coluna direita: ações ----------

        Button btnConcluir = new Button("📦 Pedido Entregue");
        btnConcluir.setStyle("-fx-background-color: #27ae60; -fx-text-fill: white; -fx-background-radius: 5; -fx-font-size: 13px;");

        Button btnRemover = new Button("🗑 Cancelar");
        btnRemover.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-background-radius: 5; -fx-font-size: 13px;");

        Button btnImprimir = new Button("🖨 Imprimir");
        btnImprimir.setStyle("-fx-background-color: #7f8c8d; -fx-text-fill: white; -fx-background-radius: 5; -fx-font-size: 13px;");
        btnImprimir.setOnAction(e -> imprimirEtiqueta(p));

        Button btnGerarNotinha = new Button("🧾 Gerar Notinha");
        btnGerarNotinha.setStyle("-fx-background-color: #8e44ad; -fx-text-fill: white; -fx-background-radius: 5; -fx-font-size: 13px;");
        btnGerarNotinha.setOnAction(e -> gerarECopiarNotinha(p));

        for (Button b : new Button[]{btnConcluir, btnRemover, btnImprimir, btnGerarNotinha}) {
            aplicarEfeitoHover(b);
            b.setPrefWidth(165);
            b.setPrefHeight(40);
        }

        ToggleButton tbCesto = new ToggleButton();
        tbCesto.setSelected(p.isNoCesto());
        tbCesto.setPrefWidth(165);
        tbCesto.setMinWidth(Region.USE_PREF_SIZE);
        tbCesto.setPrefHeight(40);
        Tooltip.install(tbCesto, new Tooltip("Marque quando o pedido estiver pronto no cesto. Clique de novo para desmarcar."));
        Runnable estilizarCesto = () -> {
            tbCesto.setText(tbCesto.isSelected() ? "✓ No Cesto" : "🧺 Pedido no Cesto");
            tbCesto.setStyle(tbCesto.isSelected()
                    ? "-fx-background-color: #16a085; -fx-text-fill: white; -fx-font-weight: bold; " +
                    "-fx-background-radius: 5; -fx-font-size: 13px; -fx-cursor: hand;"
                    : "-fx-background-color: white; -fx-text-fill: #16a085; -fx-border-color: #16a085; " +
                    "-fx-border-width: 2; -fx-border-radius: 5; -fx-background-radius: 5; -fx-font-size: 13px; -fx-cursor: hand;");
        };
        tbCesto.selectedProperty().addListener((obs, antes, agora) -> estilizarCesto.run());
        estilizarCesto.run();
        tbCesto.setOnAction(e -> {
            pedidoController.alternarNoCesto(p);
            tbCesto.setSelected(p.isNoCesto()); // volta ao estado real se não gravou
        });

        javafx.scene.image.ImageView btnWhatsApp = new javafx.scene.image.ImageView(
                new javafx.scene.image.Image(getClass().getResourceAsStream("/images/whatsapp.png"))
        );
        btnWhatsApp.setFitWidth(32);
        btnWhatsApp.setFitHeight(32);
        btnWhatsApp.setPreserveRatio(true);
        btnWhatsApp.setStyle("-fx-cursor: hand;");
        Tooltip.install(btnWhatsApp, new Tooltip("Abrir WhatsApp do cliente"));
        btnWhatsApp.setOnMouseClicked(e -> abrirWhatsAppCliente(p));

        javafx.animation.ScaleTransition escalarCimaWpp = new javafx.animation.ScaleTransition(Duration.millis(150), btnWhatsApp);
        escalarCimaWpp.setToX(1.15);
        escalarCimaWpp.setToY(1.15);
        javafx.animation.ScaleTransition escalarBaixoWpp = new javafx.animation.ScaleTransition(Duration.millis(150), btnWhatsApp);
        escalarBaixoWpp.setToX(1.0);
        escalarBaixoWpp.setToY(1.0);
        btnWhatsApp.setOnMouseEntered(e -> { escalarBaixoWpp.stop(); escalarCimaWpp.playFromStart(); });
        btnWhatsApp.setOnMouseExited(e -> { escalarCimaWpp.stop(); escalarBaixoWpp.playFromStart(); });

        ToggleButton tbNotinha = criarMarcador("Notinha", "#8e44ad", p.isPrecisaNotinha(),
                "Precisa de notinha? Clique para marcar ou desmarcar.");
        tbNotinha.setOnAction(e -> {
            pedidoController.alternarNotinha(p);
            tbNotinha.setSelected(p.isPrecisaNotinha()); // volta ao estado real se não gravou
            if (filtroNotinha || filtroNotaFiscal) carregarPedidos();
        });

        ToggleButton tbNotaFiscal = criarMarcador("NF", "#e67e22", p.isPrecisaNf(),
                "Precisa de nota fiscal? Clique para marcar ou desmarcar.");
        tbNotaFiscal.setOnAction(e -> {
            pedidoController.alternarNotaFiscal(p);
            tbNotaFiscal.setSelected(p.isPrecisaNf());
            if (filtroNotinha || filtroNotaFiscal) carregarPedidos();
        });

        HBox linhaMarcadores = new HBox(8, btnWhatsApp, tbNotinha, tbNotaFiscal);
        linhaMarcadores.setAlignment(Pos.CENTER);

        btnConcluir.setOnAction(e -> {
            String erroValor = pedidoController.validarConclusao(p);
            if (erroValor != null) {
                mostrarAlerta(erroValor);
                return;
            }

            Alert confirmar = new Alert(Alert.AlertType.CONFIRMATION,
                    "Confirmar a entrega do pedido de " + p.getClienteNome() + "?", ButtonType.YES, ButtonType.NO);
            prepararDialogo(confirmar, "Pedido Entregue");
            confirmar.setHeaderText(null);
            if (confirmar.showAndWait().orElse(ButtonType.NO) != ButtonType.YES) return;

            pedidoController.concluirPedido(p);

            card.setStyle(
                    "-fx-background-color: #d5f5e3; -fx-background-radius: 8; " +
                            "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 6, 0, 0, 2);"
            );
            lblNome.setText("✅ " + lblNome.getText());

            FadeTransition fade = new FadeTransition(Duration.millis(1500), card);
            fade.setFromValue(1.0);
            fade.setToValue(0.0);
            fade.setDelay(Duration.millis(800));
            fade.setOnFinished(ev -> carregarPedidos());
            fade.play();
        });

        btnRemover.setOnAction(e -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Cancelar pedido de " + p.getClienteNome() + "?");
            prepararDialogo(confirm, "Cancelar Pedido");
            confirm.showAndWait().ifPresent(r -> {
                if (r == ButtonType.OK) {
                    pedidoController.removerPedido(p.getId());
                    carregarPedidos();
                }
            });
        });

        VBox colunaDireita = new VBox(16, btnConcluir, tbCesto, btnRemover, btnImprimir, btnGerarNotinha, linhaMarcadores);
        colunaDireita.setAlignment(Pos.TOP_CENTER);
        colunaDireita.setPrefWidth(180);
        colunaDireita.setMinWidth(0);
        HBox.setHgrow(colunaDireita, Priority.ALWAYS);

        HBox conteudo = new HBox(20, colunaEsquerda, colunaMeio, colunaDireita);
        conteudo.setAlignment(Pos.TOP_LEFT);

        VBox topo = new VBox(10, barra, conteudo);
        VBox.setVgrow(topo, Priority.ALWAYS);

        card.getChildren().addAll(topo);
        return card;
    }

    /** Campo "O que falta?" dos pedidos fora do prazo: editável no próprio card, salva ao sair do campo. */
    private List<Node> criarCampoOQueFalta(Pedido p) {
        Label titulo = criarTituloSecao("❓ O que falta?", "#2c3e50", "white");

        TextArea taFalta = new TextArea(nvl(p.getOQueFalta()));
        taFalta.setPromptText("Clique para escrever o que falta...");
        taFalta.setWrapText(true);
        taFalta.setPrefRowCount(3);
        taFalta.setMaxWidth(220);
        taFalta.setStyle("-fx-font-size: 13px; -fx-control-inner-background: #fdf2e9;");
        taFalta.getProperties().put(EDICAO_NO_CARD, Boolean.TRUE);

        Label lblSalvo = new Label("✔ salvo");
        lblSalvo.setStyle("-fx-font-size: 11px; -fx-text-fill: #27ae60; -fx-font-weight: bold;");
        lblSalvo.setVisible(false);

        taFalta.focusedProperty().addListener((obs, tinhaFoco, temFoco) -> {
            if (temFoco) return;
            String novo = taFalta.getText() == null ? "" : taFalta.getText().trim();
            if (novo.equals(nvl(p.getOQueFalta()).trim())) return;
            pedidoController.alterarOQueFalta(p, novo);
            if (nvl(p.getOQueFalta()).trim().equals(novo)) {
                lblSalvo.setText("✔ salvo");
                lblSalvo.setStyle("-fx-font-size: 11px; -fx-text-fill: #27ae60; -fx-font-weight: bold;");
            } else {
                lblSalvo.setText("⚠ não foi possível salvar");
                lblSalvo.setStyle("-fx-font-size: 11px; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
            }
            lblSalvo.setOpacity(1);
            lblSalvo.setVisible(true);
            FadeTransition fade = new FadeTransition(Duration.millis(1200), lblSalvo);
            fade.setDelay(Duration.millis(1500));
            fade.setToValue(0);
            fade.play();
        });

        VBox.setMargin(titulo, new Insets(8, 0, 0, 0));
        return List.of(titulo, taFalta, lblSalvo);
    }

    private Label criarTituloSecao(String texto, String fundo, String corTexto) {
        Label lbl = new Label(texto);
        lbl.setAlignment(Pos.CENTER);
        lbl.setMinWidth(140);
        lbl.setStyle(
                "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: " + corTexto + "; " +
                        "-fx-background-color: " + fundo + "; -fx-background-radius: 6; -fx-padding: 4 12 4 12;"
        );
        return lbl;
    }

    /** Botão que fica marcado/desmarcado (Notinha, NF) ao lado do WhatsApp. */
    private ToggleButton criarMarcador(String texto, String cor, boolean selecionado, String dica) {
        ToggleButton tb = new ToggleButton();
        tb.setSelected(selecionado);
        tb.setPrefHeight(32);
        tb.setMinWidth(Region.USE_PREF_SIZE);
        Tooltip.install(tb, new Tooltip(dica));
        Runnable estilizar = () -> {
            tb.setText((tb.isSelected() ? "✓ " : "") + texto);
            tb.setStyle(tb.isSelected()
                    ? "-fx-background-color: " + cor + "; -fx-text-fill: white; -fx-font-weight: bold; " +
                    "-fx-font-size: 12px; -fx-background-radius: 16; -fx-padding: 4 10 4 10; -fx-cursor: hand;"
                    : "-fx-background-color: white; -fx-text-fill: #95a5a6; -fx-font-size: 12px; " +
                    "-fx-border-color: #bdc3c7; -fx-border-radius: 16; -fx-background-radius: 16; " +
                    "-fx-padding: 4 10 4 10; -fx-cursor: hand;");
        };
        tb.selectedProperty().addListener((obs, antes, agora) -> estilizar.run());
        estilizar.run();
        return tb;
    }

    // ------------------------------------------------------------
    // Edição clicando nas informações do card
    // ------------------------------------------------------------

    private void tornarEditavel(Label lbl, String dica, Runnable acao) {
        String estiloBase = lbl.getStyle();
        lbl.setCursor(Cursor.HAND);
        Tooltip.install(lbl, new Tooltip(dica));
        lbl.setOnMouseEntered(e -> lbl.setStyle(estiloBase +
                " -fx-background-color: #d6eaf8; -fx-background-radius: 4; -fx-underline: true;"));
        lbl.setOnMouseExited(e -> lbl.setStyle(estiloBase));
        lbl.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) acao.run();
        });
    }

    private void editarNome(Pedido p) {
        pedirTexto("Cliente", "Nome do cliente:", p.getClienteNome(), false, false).ifPresent(novo -> {
            String erro = pedidoController.alterarCliente(p, novo);
            if (erro != null) mostrarAlerta(erro);
            carregarPedidos();
        });
    }

    private void editarTelefone(Pedido p) {
        pedirTexto("Telefone", "Telefone do cliente:", p.getClienteTelefone(), false, true).ifPresent(novo -> {
            pedidoController.alterarTelefone(p, novo);
            carregarPedidos();
        });
    }

    private void editarAnotacao(Pedido p) {
        pedirTexto("Anotações", "Anotações do pedido:", p.getAnotacao(), true, false).ifPresent(novo -> {
            pedidoController.alterarAnotacao(p, novo);
            carregarPedidos();
        });
    }

    private void editarTipo(Pedido p) {
        escolherOpcao("Personalização", "Alterar a personalização para:",
                Arrays.asList(TipoPersonalizacao.values()), p.getTipoPersonalizacao(), Enum::name)
                .ifPresent(novo -> {
                    pedidoController.alterarTipo(p, novo);
                    carregarPedidos();
                });
    }

    private void editarAtendente(Pedido p) {
        escolherOpcao("Atendente", "Alterar a atendente para:",
                AtendimentoView.ATENDENTES, p.getAtendente(), Function.identity())
                .ifPresent(novo -> {
                    pedidoController.alterarAtendente(p, novo);
                    carregarPedidos();
                });
    }

    private void editarEntrega(Pedido p) {
        Dialog<LocalDate> dialog = new Dialog<>();
        prepararDialogo(dialog, "Data de Entrega");
        dialog.setHeaderText("Nova data de entrega:");
        DatePicker dp = new DatePicker(p.getDataEntrega());
        dp.setStyle("-fx-font-size: 14px;");
        dialog.getDialogPane().setContent(dp);
        ButtonType salvar = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(salvar, ButtonType.CANCEL);
        dialog.setResultConverter(bt -> bt == salvar ? dp.getValue() : null);
        dialog.showAndWait().ifPresent(data -> {
            String erro = pedidoController.alterarEntrega(p, data);
            if (erro != null) mostrarAlerta(erro);
            carregarPedidos();
        });
    }

    private void editarValor(Pedido p) {
        Dialog<ButtonType> dialog = new Dialog<>();
        prepararDialogo(dialog, "Valor");
        dialog.setHeaderText("Valor do pedido (R$):");

        TextField tfValor = new TextField(p.getValor() != null ? p.getValor().toPlainString() : "");
        tfValor.setPromptText("Ex: 65.00");
        tfValor.setPrefWidth(160);

        ToggleButton tbACombinar = new ToggleButton("A combinar");
        String estiloDesmarcado = "-fx-font-size: 12px; -fx-background-radius: 6; -fx-background-color: #ecf0f1; -fx-text-fill: #2c3e50;";
        String estiloMarcado = "-fx-font-size: 12px; -fx-background-radius: 6; -fx-background-color: #8e44ad; -fx-text-fill: white;";
        tbACombinar.selectedProperty().addListener((obs, antes, marcado) -> {
            tfValor.setDisable(marcado);
            tbACombinar.setStyle(marcado ? estiloMarcado : estiloDesmarcado);
        });
        tbACombinar.setSelected(p.isValorACombinar());
        tbACombinar.setStyle(p.isValorACombinar() ? estiloMarcado : estiloDesmarcado);
        tfValor.setDisable(p.isValorACombinar());

        Label aviso = new Label("\"A combinar\" muda o pagamento para PAGAR_NA_RETIRADA.");
        aviso.setStyle("-fx-font-size: 11px; -fx-text-fill: #7f8c8d;");

        VBox box = new VBox(8, new HBox(8, tfValor, tbACombinar), aviso);
        dialog.getDialogPane().setContent(box);
        ButtonType salvar = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(salvar, ButtonType.CANCEL);
        Platform.runLater(tfValor::requestFocus);

        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != salvar) return;
        String erro = pedidoController.alterarValor(p, tfValor.getText(), tbACombinar.isSelected());
        if (erro != null) mostrarAlerta(erro);
        carregarPedidos();
    }

    private void editarResta(Pedido p) {
        String atual = p.getResta() != null ? p.getResta().toPlainString() : "";
        pedirTexto("Resta", "Quanto falta pagar (R$)?", atual, false, false).ifPresent(novo -> {
            String erro = pedidoController.alterarPagamento(p, StatusPagamento.PARCIAL, novo);
            if (erro != null) mostrarAlerta(erro);
            carregarPedidos();
        });
    }

    private void editarPagamento(Pedido p) {
        if (p.isValorACombinar()) {
            mostrarAlerta("ℹ Este pedido está com valor a combinar, então o pagamento fica PAGAR_NA_RETIRADA.\n" +
                    "Clique no valor para informá-lo e depois altere o pagamento.");
            return;
        }
        Optional<StatusPagamento> escolha = escolherOpcao("Pagamento", "Alterar o pagamento para:",
                Arrays.asList(StatusPagamento.values()), p.getStatusPagamento(), Enum::name);
        if (escolha.isEmpty()) return;

        String textoResta = null;
        if (escolha.get() == StatusPagamento.PARCIAL) {
            String atual = p.getResta() != null ? p.getResta().toPlainString() : "";
            Optional<String> resta = pedirTexto("Resta", "Quanto falta pagar (R$)?", atual, false, false);
            if (resta.isEmpty()) return;
            textoResta = resta.get();
        }
        String erro = pedidoController.alterarPagamento(p, escolha.get(), textoResta);
        if (erro != null) mostrarAlerta(erro);
        carregarPedidos();
    }

    /**
     * Mostra as opções diferentes da atual como botões, mais um "Manter ..." que não altera nada.
     * Retorna vazio se o usuário mantiver ou fechar a janela.
     */
    private <T> Optional<T> escolherOpcao(String titulo, String pergunta, List<T> opcoes, T atual,
                                          Function<T, String> rotulo) {
        Dialog<T> dialog = new Dialog<>();
        prepararDialogo(dialog, titulo);
        dialog.setHeaderText(pergunta);

        VBox box = new VBox(8);
        box.setPadding(new Insets(10, 10, 0, 10));
        box.setMinWidth(300);

        String estiloOpcao = "-fx-background-color: #2980b9; -fx-text-fill: white; -fx-font-size: 14px; " +
                "-fx-font-weight: bold; -fx-background-radius: 6; -fx-padding: 10; -fx-cursor: hand;";
        for (T opcao : opcoes) {
            if (Objects.equals(opcao, atual)) continue;
            Button b = new Button(rotulo.apply(opcao));
            b.setMaxWidth(Double.MAX_VALUE);
            b.setStyle(estiloOpcao);
            b.setOnAction(e -> dialog.setResult(opcao));
            box.getChildren().add(b);
        }

        Button manter = new Button(atual != null ? "Manter " + rotulo.apply(atual) : "Cancelar");
        manter.setMaxWidth(Double.MAX_VALUE);
        manter.setStyle("-fx-background-color: #ecf0f1; -fx-text-fill: #2c3e50; -fx-font-size: 14px; " +
                "-fx-background-radius: 6; -fx-padding: 10; -fx-cursor: hand;");
        manter.setOnAction(e -> dialog.close());
        box.getChildren().add(manter);

        dialog.getDialogPane().setContent(box);
        // Botão oculto: permite fechar a janela pelo X / Esc.
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CANCEL);
        Node cancelar = dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
        cancelar.setVisible(false);
        cancelar.setManaged(false);
        dialog.setResultConverter(bt -> null);

        return dialog.showAndWait();
    }

    private Optional<String> pedirTexto(String titulo, String pergunta, String atual,
                                        boolean multilinha, boolean mascaraTelefone) {
        Dialog<String> dialog = new Dialog<>();
        prepararDialogo(dialog, titulo);
        dialog.setHeaderText(pergunta);

        TextInputControl campo;
        if (multilinha) {
            TextArea ta = new TextArea(nvl(atual));
            ta.setWrapText(true);
            ta.setPrefRowCount(5);
            ta.setPrefWidth(400);
            campo = ta;
        } else {
            TextField tf = new TextField(nvl(atual));
            tf.setPrefWidth(300);
            campo = tf;
        }
        campo.setStyle("-fx-font-size: 14px;");
        if (mascaraTelefone) {
            campo.textProperty().addListener((obs, antes, agora) -> {
                String formatado = Texto.formatarTelefone(agora);
                if (!formatado.equals(agora)) {
                    campo.setText(formatado);
                    campo.positionCaret(formatado.length());
                }
            });
        }

        dialog.getDialogPane().setContent(campo);
        ButtonType salvar = new ButtonType("Salvar", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(salvar, ButtonType.CANCEL);
        dialog.setResultConverter(bt -> bt == salvar ? campo.getText() : null);
        Platform.runLater(() -> {
            campo.requestFocus();
            campo.end();
        });
        return dialog.showAndWait();
    }

    private void prepararDialogo(Dialog<?> dialog, String titulo) {
        dialog.setTitle(titulo);
        if (root.getScene() != null && root.getScene().getWindow() != null) {
            dialog.initOwner(root.getScene().getWindow());
        }
    }

    // ============================================================
    // PÁGINA 2 — DEMANDAS DE PEDIDOS
    // ============================================================

    private VBox construirPaginaDemandas() {
        VBox pagina = new VBox(15);

        Label titulo = new Label("📢 Demandas de Pedidos");
        titulo.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        HBox cabecalho = new HBox(14, titulo);
        cabecalho.setAlignment(Pos.CENTER_LEFT);

        Button btnFiltroTodosDemanda = new Button("Todos");
        btnFiltroTodosDemanda.setStyle(estiloChip(true));

        ToggleButton chipMarco = criarChipFiltro("MARCO");
        ToggleButton chipSimone = criarChipFiltro("SIMONE");

        chipMarco.setOnAction(e -> {
            if (chipMarco.isSelected()) filtrosDemandaSelecionados.add("MARCO");
            else filtrosDemandaSelecionados.remove("MARCO");
            btnFiltroTodosDemanda.setStyle(estiloChip(filtrosDemandaSelecionados.isEmpty()));
            carregarDemandas();
        });
        chipSimone.setOnAction(e -> {
            if (chipSimone.isSelected()) filtrosDemandaSelecionados.add("SIMONE");
            else filtrosDemandaSelecionados.remove("SIMONE");
            btnFiltroTodosDemanda.setStyle(estiloChip(filtrosDemandaSelecionados.isEmpty()));
            carregarDemandas();
        });
        btnFiltroTodosDemanda.setOnAction(e -> {
            filtrosDemandaSelecionados.clear();
            chipMarco.setSelected(false);
            chipSimone.setSelected(false);
            btnFiltroTodosDemanda.setStyle(estiloChip(true));
            carregarDemandas();
        });

        Label lblFiltrarTitulo = new Label("Filtrar:");
        lblFiltrarTitulo.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: white;");

        FlowPane filtros = new FlowPane(8, 8);
        filtros.setAlignment(Pos.CENTER_LEFT);
        filtros.getChildren().addAll(lblFiltrarTitulo, btnFiltroTodosDemanda, chipMarco, chipSimone);

        VBox compartimentoFiltros = new VBox(filtros);
        compartimentoFiltros.setPadding(new Insets(14));
        compartimentoFiltros.setStyle("-fx-background-color: #2980b9; -fx-background-radius: 10;");

        TextField tfPesquisaDemanda = new TextField();
        tfPesquisaDemanda.setPromptText("🔍 Pesquisar por nome, código ou data do pedido...");
        tfPesquisaDemanda.setPrefWidth(320);
        tfPesquisaDemanda.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 6; " +
                        "-fx-border-color: #dcdde1; -fx-border-radius: 6;"
        );
        tfPesquisaDemanda.textProperty().addListener((obs, oldVal, newVal) -> {
            textoPesquisaDemanda = Texto.normalizar(newVal);
            carregarDemandas();
        });

        VBox linhaFiltrosEPesquisa = new VBox(10, compartimentoFiltros, tfPesquisaDemanda);

        gridDemandas = new GridPane();
        gridDemandas.setHgap(12);
        gridDemandas.setVgap(12);
        gridDemandas.setPadding(new Insets(4));

        ColumnConstraints col1 = new ColumnConstraints();
        col1.setPercentWidth(50);
        col1.setFillWidth(true);
        ColumnConstraints col2 = new ColumnConstraints();
        col2.setPercentWidth(50);
        col2.setFillWidth(true);
        gridDemandas.getColumnConstraints().addAll(col1, col2);

        ScrollPane scroll = new ScrollPane(gridDemandas);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: transparent;");

        pagina.getChildren().addAll(cabecalho, linhaFiltrosEPesquisa, scroll);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        return pagina;
    }

    private void carregarDemandas() {
        if (gridDemandas == null) return;
        gridDemandas.getChildren().clear();

        List<DemandaPedido> todasDemandas = demandaController.listarDemandas();

        if (lblContadorDemandas != null) {
            int total = todasDemandas.size();
            if (total > 0) {
                lblContadorDemandas.setText(String.valueOf(total));
                lblContadorDemandas.setVisible(true);
                lblContadorDemandas.setManaged(true);
            } else {
                lblContadorDemandas.setVisible(false);
                lblContadorDemandas.setManaged(false);
            }
        }

        List<DemandaPedido> demandas = todasDemandas.stream()
                .filter(d -> filtrosDemandaSelecionados.isEmpty() || filtrosDemandaSelecionados.contains(d.getDestinatario()))
                .filter(d -> {
                    if (textoPesquisaDemanda.isBlank()) return true;
                    String nome = Texto.normalizar(d.getPedidoClienteNome());
                    String codigo = extrairCodigo(d.getPedidoClienteTelefone());
                    String data = d.getPedidoDataEntrega() != null ? d.getPedidoDataEntrega().format(fmt) : "";
                    String texto = Texto.normalizar(d.getTexto());
                    return nome.contains(textoPesquisaDemanda) || codigo.contains(textoPesquisaDemanda)
                            || data.contains(textoPesquisaDemanda) || texto.contains(textoPesquisaDemanda);
                })
                .toList();

        // O primeiro "card" é sempre o botão grande de adicionar demanda.
        List<Node> cards = new ArrayList<>();
        cards.add(criarCardAdicionarDemanda());
        for (DemandaPedido d : demandas) {
            VBox card = criarCardDemanda(d);
            card.setMinHeight(160);
            cards.add(card);
        }

        gridDemandas.getRowConstraints().clear();
        for (int i = 0; i < cards.size(); i++) {
            GridPane.setValignment(cards.get(i), javafx.geometry.VPos.TOP);
            gridDemandas.add(cards.get(i), i % 2, i / 2);
        }
        if (demandas.isEmpty()) {
            Label vazio = new Label("Nenhuma demanda encontrada.");
            vazio.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 14px;");
            gridDemandas.add(vazio, 1, 0);
        }
        for (int row = 0; row <= cards.size() / 2; row++) {
            RowConstraints rc = new RowConstraints();
            rc.setVgrow(Priority.NEVER);
            rc.setFillHeight(false);
            gridDemandas.getRowConstraints().add(rc);
        }
    }

    private Button criarCardAdicionarDemanda() {
        Label mais = new Label("➕");
        mais.setStyle("-fx-font-size: 34px; -fx-text-fill: #8e44ad;");
        Label texto = new Label("Adicionar demanda");
        texto.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #8e44ad;");
        VBox conteudo = new VBox(6, mais, texto);
        conteudo.setAlignment(Pos.CENTER);

        Button btn = new Button();
        btn.setGraphic(conteudo);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setMinHeight(160);
        String normal = "-fx-background-color: #f5eef8; -fx-border-color: #8e44ad; -fx-border-width: 2; " +
                "-fx-border-style: segments(10, 6); -fx-border-radius: 8; -fx-background-radius: 8; -fx-cursor: hand;";
        String hover = normal.replace("#f5eef8", "#ebdef0");
        btn.setStyle(normal);
        btn.setOnMouseEntered(e -> btn.setStyle(hover));
        btn.setOnMouseExited(e -> btn.setStyle(normal));
        btn.setOnAction(e -> abrirBuscaPedidoParaDemanda());
        return btn;
    }

    private VBox criarCardDemanda(DemandaPedido d) {
        VBox card = new VBox(10);
        card.setPadding(new Insets(14));
        card.setMaxWidth(Double.MAX_VALUE);
        card.setStyle(
                "-fx-background-color: white; -fx-background-radius: 8; " +
                        "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.08), 6, 0, 0, 2);"
        );

        HBox barra = new HBox();
        barra.setPrefHeight(6);
        barra.setMaxWidth(Double.MAX_VALUE);
        // Cor própria das demandas: não segue o prazo do pedido.
        barra.setStyle("-fx-background-color: #8e44ad; -fx-background-radius: 4;");

        String codigo = extrairCodigo(d.getPedidoClienteTelefone());
        Label lblNome = new Label(d.getPedidoClienteNome() + (codigo.isEmpty() ? "" : " " + codigo));
        lblNome.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        lblNome.setWrapText(true);

        Label lblDestinatario = new Label("→ " + d.getDestinatario());
        lblDestinatario.setStyle(
                "-fx-background-color: #ecf0f1; -fx-padding: 2 8 2 8; " +
                        "-fx-background-radius: 10; -fx-font-size: 12px; -fx-text-fill: #7f8c8d;"
        );
        tornarEditavel(lblDestinatario, "Clique para alterar o destinatário", () ->
                escolherOpcao("Destinatário", "Enviar a demanda para:", List.of("MARCO", "SIMONE"),
                        d.getDestinatario(), Function.identity())
                        .ifPresent(novo -> {
                            demandaController.editarDemanda(d, d.getTexto(), novo);
                            carregarDemandas();
                        }));

        HBox cabecalho = new HBox(10, lblNome, lblDestinatario);
        cabecalho.setAlignment(Pos.CENTER_LEFT);

        Label lblTexto = new Label(d.getTexto());
        lblTexto.setStyle("-fx-font-size: 13px; -fx-text-fill: #555;");
        lblTexto.setWrapText(true);
        tornarEditavel(lblTexto, "Clique para editar a demanda", () ->
                pedirTexto("Demanda", "Texto da demanda:", d.getTexto(), true, false).ifPresent(novo -> {
                    if (novo.isBlank()) {
                        mostrarAlerta("⚠ A demanda não pode ficar vazia.");
                        return;
                    }
                    demandaController.editarDemanda(d, novo, d.getDestinatario());
                    carregarDemandas();
                }));

        HBox acoes = new HBox(8);
        acoes.setAlignment(Pos.CENTER_RIGHT);

        Button btnRemover = new Button("🗑 Cancelar");
        btnRemover.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-background-radius: 5; -fx-font-size: 13px;");
        btnRemover.setOnAction(e -> {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Cancelar esta demanda?");
            prepararDialogo(confirm, "Cancelar Demanda");
            confirm.showAndWait().ifPresent(r -> {
                if (r == ButtonType.OK) {
                    demandaController.removerDemanda(d.getId());
                    carregarDemandas();
                }
            });
        });

        acoes.getChildren().add(btnRemover);

        card.getChildren().addAll(barra, cabecalho, lblTexto, acoes);
        return card;
    }

    private void abrirBuscaPedidoParaDemanda() {
        Dialog<Void> dialog = new Dialog<>();
        prepararDialogo(dialog, "Nova Demanda");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        VBox box = new VBox(10);
        box.setPadding(new Insets(20));
        box.setPrefWidth(420);

        TextField tfBusca = new TextField();
        tfBusca.setPromptText("🔍 Pesquisar pedido por nome, código ou data...");
        tfBusca.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 6; " +
                        "-fx-border-color: #dcdde1; -fx-border-radius: 6;"
        );

        VBox resultados = new VBox(8);
        ScrollPane scrollResultados = new ScrollPane(resultados);
        scrollResultados.setFitToWidth(true);
        scrollResultados.setPrefHeight(300);

        Runnable atualizarResultados = () -> {
            resultados.getChildren().clear();
            List<Pedido> pedidos = demandaController.buscarPedidosParaVincular(tfBusca.getText(), fmt);

            if (pedidos.isEmpty()) {
                Label vazio = new Label("Nenhum pedido encontrado.");
                vazio.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 13px;");
                resultados.getChildren().add(vazio);
                return;
            }

            for (Pedido p : pedidos) {
                String codigo = extrairCodigo(p.getClienteTelefone());
                Button btnPedido = new Button(p.getClienteNome() + (codigo.isEmpty() ? "" : " " + codigo) +
                        "  •  " + p.getDataEntrega().format(fmt));
                btnPedido.setMaxWidth(Double.MAX_VALUE);
                btnPedido.setStyle(
                        "-fx-background-color: #ecf0f1; -fx-text-fill: #2c3e50; " +
                                "-fx-alignment: CENTER_LEFT; -fx-font-size: 13px; -fx-background-radius: 6;"
                );
                btnPedido.setOnAction(e -> {
                    dialog.close();
                    Platform.runLater(() -> abrirFormularioNovaDemanda(p));
                });
                resultados.getChildren().add(btnPedido);
            }
        };

        tfBusca.textProperty().addListener((obs, oldVal, newVal) -> atualizarResultados.run());
        atualizarResultados.run();

        box.getChildren().addAll(new Label("Selecione o pedido:"), tfBusca, scrollResultados);
        dialog.getDialogPane().setContent(box);
        dialog.showAndWait();
    }

    private void abrirFormularioNovaDemanda(Pedido p) {
        Dialog<ButtonType> dialog = new Dialog<>();
        prepararDialogo(dialog, "Nova Demanda para " + p.getClienteNome());

        TextArea taTexto = new TextArea();
        taTexto.setPromptText("Escreva a demanda...");
        taTexto.setPrefRowCount(4);

        ComboBox<String> cbDestinatario = new ComboBox<>();
        cbDestinatario.getItems().addAll("MARCO", "SIMONE");
        cbDestinatario.setPromptText("Selecione...");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));
        grid.add(new Label("Texto:"), 0, 0); grid.add(taTexto, 1, 0);
        grid.add(new Label("Destinatário:"), 0, 1); grid.add(cbDestinatario, 1, 1);

        dialog.getDialogPane().setContent(grid);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                String erro = demandaController.salvarNovaDemanda(p.getId(), taTexto.getText(), cbDestinatario.getValue());
                if (erro != null) {
                    mostrarAlerta(erro);
                    return;
                }
                carregarDemandas();
            }
        });
    }

    // ============================================================
    // AUXILIARES
    // ============================================================

    private static String nvl(String s) {
        return s == null ? "" : s;
    }

    private static String moeda(BigDecimal valor) {
        return "R$ " + valor.setScale(2, RoundingMode.HALF_UP);
    }

    private String extrairCodigo(String telefone) {
        if (telefone == null || telefone.isBlank()) return "";
        String numeros = telefone.replaceAll("[^0-9]", "");
        if (numeros.length() < 4) return "";
        return numeros.substring(numeros.length() - 4);
    }

    private ToggleButton criarChipFiltro(String texto) {
        ToggleButton tb = new ToggleButton(texto);
        tb.setStyle(estiloChip(false));
        tb.selectedProperty().addListener((obs, oldVal, novoValor) -> tb.setStyle(estiloChip(novoValor)));
        return tb;
    }

    private String estiloChip(boolean selecionado) {
        if (selecionado) {
            return "-fx-background-color: rgba(255,255,255,0.25); -fx-text-fill: white; " +
                    "-fx-background-radius: 20; -fx-font-size: 12px; -fx-font-weight: bold; " +
                    "-fx-padding: 5 14 5 14; -fx-cursor: hand;";
        } else {
            return "-fx-background-color: white; -fx-text-fill: #2980b9; " +
                    "-fx-background-radius: 20; -fx-font-size: 12px; -fx-font-weight: bold; " +
                    "-fx-padding: 5 14 5 14; -fx-cursor: hand;";
        }
    }

    private void aplicarEfeitoHover(Button btn) {
        javafx.animation.ScaleTransition scaleUp = new javafx.animation.ScaleTransition(Duration.millis(150), btn);
        scaleUp.setToX(1.08);
        scaleUp.setToY(1.08);

        javafx.animation.ScaleTransition scaleDown = new javafx.animation.ScaleTransition(Duration.millis(150), btn);
        scaleDown.setToX(1.0);
        scaleDown.setToY(1.0);

        btn.setOnMouseEntered(e -> {
            scaleDown.stop();
            scaleUp.playFromStart();
            btn.setEffect(new javafx.scene.effect.DropShadow(12, javafx.scene.paint.Color.web("#000000", 0.35)));
        });
        btn.setOnMouseExited(e -> {
            scaleUp.stop();
            scaleDown.playFromStart();
            btn.setEffect(null);
        });
    }

    private void imprimirEtiqueta(Pedido p) {
        String codigo = extrairCodigo(p.getClienteTelefone());
        String nomeCompleto = p.getClienteNome() + (codigo.isEmpty() ? "" : " " + codigo);

        List<String> linhas = new ArrayList<>();
        linhas.add("INVENTY STAMP");
        linhas.add("--------------");
        linhas.add("Cliente: " + nomeCompleto);
        if (p.getClienteTelefone() != null && !p.getClienteTelefone().isBlank())
            linhas.add("Telefone: " + p.getClienteTelefone());
        linhas.add("Prazo: " + p.getDataEntrega().format(fmt));
        linhas.add("Tipo: " + p.getTipoPersonalizacao().name());
        linhas.add("Pagamento: " + p.getStatusPagamento().name());
        if (p.getAtendente() != null && !p.getAtendente().isBlank())
            linhas.add("Atendente: " + p.getAtendente());
        if (p.isPrecisaNf())
            linhas.add("Precisa de NF");
        if (p.isPrecisaNotinha())
            linhas.add("Precisa de Notinha");
        if (p.getValor() != null)
            linhas.add("Valor: " + moeda(p.getValor()));
        if (p.getResta() != null && p.getStatusPagamento() == StatusPagamento.PARCIAL)
            linhas.add("Resta: " + moeda(p.getResta()));
        linhas.add("--------------");
        if (p.getAnotacao() != null && !p.getAnotacao().isBlank()) {
            linhas.add("Obs:");
            String anotacao = p.getAnotacao()
                    .replace("\r\n", " ")
                    .replace("\n", " ")
                    .replace("\r", " ")
                    .trim();
            int maxChars = 30;
            while (anotacao.length() > maxChars) {
                int corte = anotacao.lastIndexOf(" ", maxChars);
                if (corte == -1) corte = maxChars;
                linhas.add(anotacao.substring(0, corte).trim());
                anotacao = anotacao.substring(corte).trim();
            }
            if (!anotacao.isBlank()) linhas.add(anotacao);
        }

        try {
            int largura = 283;
            int altura = 425;
            java.awt.image.BufferedImage imagem = new java.awt.image.BufferedImage(
                    largura, altura, java.awt.image.BufferedImage.TYPE_INT_RGB);

            java.awt.Graphics2D g = imagem.createGraphics();
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, largura, altura);
            g.setColor(java.awt.Color.BLACK);
            g.setFont(new java.awt.Font("Monospaced", java.awt.Font.PLAIN, 14));

            int y = 30;
            for (String linha : linhas) {
                if (linha.equals("INVENTY STAMP")) {
                    g.setFont(new java.awt.Font("Monospaced", java.awt.Font.BOLD, 16));
                } else {
                    g.setFont(new java.awt.Font("Monospaced", java.awt.Font.PLAIN, 13));
                }
                g.drawString(linha, 10, y);
                y += 22;
            }
            g.dispose();

            java.awt.print.PrinterJob printerJob = java.awt.print.PrinterJob.getPrinterJob();

            javax.print.PrintService[] services = javax.print.PrintServiceLookup.lookupPrintServices(null, null);
            javax.print.PrintService servico = null;
            for (javax.print.PrintService s : services) {
                if (s.getName().equalsIgnoreCase("LABEL em inventy-kennia") ||
                        s.getName().equalsIgnoreCase("LABEL") ||
                        s.getName().toLowerCase().contains("label")) {
                    servico = s;
                    break;
                }
            }

            if (servico == null) {
                mostrarAlerta("Impressora LABEL não encontrada!");
                return;
            }

            printerJob.setPrintService(servico);

            java.awt.print.PageFormat pf = printerJob.defaultPage();
            java.awt.print.Paper paper = new java.awt.print.Paper();
            double larguraPaper = 100 / 25.4 * 72;
            double alturaPaper = 150 / 25.4 * 72;
            paper.setSize(larguraPaper, alturaPaper);
            paper.setImageableArea(0, 0, larguraPaper, alturaPaper);
            pf.setPaper(paper);
            pf.setOrientation(java.awt.print.PageFormat.PORTRAIT);

            java.awt.image.BufferedImage imagemFinal = imagem;
            printerJob.setPrintable((graphics, pageFormat, pageIndex) -> {
                if (pageIndex > 0) return java.awt.print.Printable.NO_SUCH_PAGE;
                graphics.drawImage(imagemFinal, 0, 0,
                        (int) pageFormat.getImageableWidth(),
                        (int) pageFormat.getImageableHeight(), null);
                return java.awt.print.Printable.PAGE_EXISTS;
            }, pf);

            printerJob.print();
            mostrarAlerta("✅ Enviado para impressora!");

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Erro: " + e.getClass().getName() + "\n" + e.getMessage());
        }
    }

    private void mostrarAlerta(String mensagem) {
        Alert.AlertType tipo = mensagem.startsWith("✅") || mensagem.startsWith("ℹ")
                ? Alert.AlertType.INFORMATION
                : Alert.AlertType.ERROR;
        Alert alert = new Alert(tipo, mensagem);
        prepararDialogo(alert, "Inventy Stamp");
        alert.showAndWait();
    }

    private void abrirWhatsAppCliente(Pedido p) {
        if (p.getClienteTelefone() == null || p.getClienteTelefone().isBlank()) {
            mostrarAlerta("Este pedido não tem telefone cadastrado.");
            return;
        }
        try {
            Sistema.abrirWhatsApp(p.getClienteTelefone());
        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Não foi possível abrir o WhatsApp: " + e.getMessage());
        }
    }

    private void gerarECopiarNotinha(Pedido p) {
        if (p.isValorACombinar() || p.getValor() == null || p.getValor().compareTo(BigDecimal.ZERO) == 0) {
            mostrarAlerta("⚠ Não é possível gerar a Notinha sem um valor informado.");
            return;
        }

        String codigo = extrairCodigo(p.getClienteTelefone());

        List<String> linhas = new ArrayList<>();
        linhas.add("INVENTY STAMP");
        linhas.add("");
        if (!codigo.isEmpty()) {
            linhas.add("CODIGO_RETIRADA:" + codigo);
        }
        linhas.add(p.getClienteNome());
        if (p.getClienteTelefone() != null && !p.getClienteTelefone().isBlank())
            linhas.add("Tel: " + p.getClienteTelefone());
        linhas.add("");
        linhas.add("Personalização: " + p.getTipoPersonalizacao().name());
        if (p.getValor() != null)
            linhas.add("Valor: " + moeda(p.getValor()));
        if (p.getResta() != null && p.getStatusPagamento() == StatusPagamento.PARCIAL)
            linhas.add("Resta: " + moeda(p.getResta()));
        linhas.add("Pagamento: " + p.getStatusPagamento().name());
        linhas.add("Confirmado em: " + p.getDataConfirmacao().format(fmt));
        linhas.add("Entrega: " + p.getDataEntrega().format(fmt));
        if (p.getAtendente() != null && !p.getAtendente().isBlank())
            linhas.add("Atendente: " + p.getAtendente());

        try {
            int largura = 420;
            int altura = 60 + (linhas.size() * 28);
            java.awt.image.BufferedImage imagem = new java.awt.image.BufferedImage(
                    largura, altura, java.awt.image.BufferedImage.TYPE_INT_RGB);

            java.awt.Graphics2D g = imagem.createGraphics();
            g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, largura, altura);
            g.setColor(java.awt.Color.BLACK);

            int y = 40;
            for (String linha : linhas) {
                if (linha.equals("INVENTY STAMP")) {
                    g.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 20));
                    g.drawString(linha, 20, y);
                } else if (linha.startsWith("CODIGO_RETIRADA:")) {
                    g.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 22));
                    g.drawString("Código de Retirada: " + linha.substring("CODIGO_RETIRADA:".length()), 20, y);
                } else if (linha.equals(p.getClienteNome())) {
                    g.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 16));
                    g.drawString(linha, 20, y);
                } else {
                    g.setFont(new java.awt.Font("Arial", java.awt.Font.PLAIN, 14));
                    g.drawString(linha, 20, y);
                }
                y += 28;
            }
            g.dispose();

            java.awt.datatransfer.Clipboard clipboard = java.awt.Toolkit.getDefaultToolkit().getSystemClipboard();
            java.awt.datatransfer.Transferable transferableImage = new java.awt.datatransfer.Transferable() {
                @Override
                public java.awt.datatransfer.DataFlavor[] getTransferDataFlavors() {
                    return new java.awt.datatransfer.DataFlavor[]{java.awt.datatransfer.DataFlavor.imageFlavor};
                }
                @Override
                public boolean isDataFlavorSupported(java.awt.datatransfer.DataFlavor flavor) {
                    return java.awt.datatransfer.DataFlavor.imageFlavor.equals(flavor);
                }
                @Override
                public Object getTransferData(java.awt.datatransfer.DataFlavor flavor) {
                    return imagem;
                }
            };
            clipboard.setContents(transferableImage, null);

            mostrarAlerta("✅ Notinha copiada! Cole com Ctrl+V.");

        } catch (Exception e) {
            e.printStackTrace();
            mostrarAlerta("Erro ao gerar a Notinha: " + e.getMessage());
        }
    }

    public VBox getView() {
        return root;
    }
}

package com.inventystamp.view;

import com.inventystamp.controller.PedidoController;
import com.inventystamp.dao.RascunhoDAO;
import com.inventystamp.model.*;
import com.inventystamp.util.Sistema;
import com.inventystamp.util.Texto;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.prefs.Preferences;

public class AtendimentoView {

    public static final List<String> ATENDENTES = List.of("Kennia", "Pedro", "Bia", "Marco");

    /** Abaixo desta largura, Rascunhos e Demanda vão para baixo do formulário. */
    private static final double LARGURA_MODO_LADO_A_LADO = 1100;

    private static final double ALTURA_CAMPO = 44;
    private static final String ESTILO_CAMPO = "-fx-font-size: 16px; -fx-background-radius: 6; -fx-border-color: #dcdde1; -fx-border-radius: 6;";
    private static final String ESTILO_CAMPO_ERRO = "-fx-font-size: 16px; -fx-background-radius: 6; -fx-border-color: #e74c3c; -fx-border-radius: 6; -fx-border-width: 2;";
    private static final String ESTILO_COMBO = "-fx-font-size: 16px;";
    private static final String ESTILO_COMBO_ERRO = "-fx-font-size: 16px; -fx-border-color: #e74c3c; -fx-border-width: 2; -fx-border-radius: 4;";
    private static final String ESTILO_ROTULO = "-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;";
    private static final String ESTILO_CARD = "-fx-background-color: white; -fx-background-radius: 10; " +
            "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 8, 0, 0, 2);";

    /** Tamanhos escolhidos pelo usuário (arrastando as divisórias), guardados neste computador. */
    private static final Preferences PREFS = Preferences.userNodeForPackage(AtendimentoView.class).node("atender");

    private final PedidoController pedidoController = new PedidoController();
    private final RascunhoDAO rascunhoDAO = new RascunhoDAO();
    private VBox root;
    private final DateTimeFormatter fmtSql = DateTimeFormatter.ISO_LOCAL_DATE;

    private TextField tfNome, tfTelefone, tfValor, tfResta;
    private ToggleButton tbACombinar;
    private TextArea taAnotacao;
    private ComboBox<TipoPersonalizacao> cbTipo;
    private ComboBox<StatusPagamento> cbPagamento;
    private TextArea taDemanda;
    private ToggleButton tbMarco, tbSimone;
    private ComboBox<String> cbAtendente;
    private DatePicker dpConfirmacao, dpEntrega;
    private VBox campoResta;
    private VBox listaRascunhos;
    private Label lblAvisoRascunho;
    private Label lblFeedback;

    private Node formCard, rascunhosCard, demandaCard;
    private StackPane areaConteudo;
    private Boolean modoLadoALado; // null = ainda não organizado

    public AtendimentoView() {
        construir();
    }

    private void construir() {
        root = new VBox(16);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #e8eaed;");
        root.getStylesheets().add(getClass().getResource("/atender.css").toExternalForm());

        Label titulo = new Label("🎧 Novo Pedido");
        titulo.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        formCard = comMargem(construirFormulario());
        rascunhosCard = comMargem(construirCardRascunhos());
        demandaCard = comMargem(construirCardDemanda());

        areaConteudo = new StackPane();
        ScrollPane scroll = new ScrollPane(areaConteudo);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setStyle("-fx-background-color: transparent; -fx-background: #e8eaed;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        root.widthProperty().addListener((obs, antes, largura) ->
                organizarLayout(largura.doubleValue() >= LARGURA_MODO_LADO_A_LADO));
        organizarLayout(true);

        root.getChildren().addAll(titulo, scroll);

        carregarRascunhos();
    }

    /** Espaço em volta do card para a sombra não ser cortada pela divisória. */
    private StackPane comMargem(Region card) {
        StackPane p = new StackPane(card);
        p.setPadding(new Insets(4));
        p.setMinSize(card.getMinWidth() + 8, card.getMinHeight() + 8);
        return p;
    }

    /**
     * Tela larga: formulário | (Rascunhos / Demanda). Tela estreita: formulário / (Rascunhos | Demanda).
     * Nos dois casos as divisórias entre os blocos podem ser arrastadas com o mouse.
     */
    private void organizarLayout(boolean ladoALado) {
        if (modoLadoALado != null && modoLadoALado == ladoALado) return;
        modoLadoALado = ladoALado;
        String modo = ladoALado ? "largo" : "estreito";

        SplitPane blocosLaterais = criarDivisoria(
                ladoALado ? Orientation.VERTICAL : Orientation.HORIZONTAL,
                modo + ".laterais", 0.5, rascunhosCard, demandaCard);
        SplitPane principal = criarDivisoria(
                ladoALado ? Orientation.HORIZONTAL : Orientation.VERTICAL,
                modo + ".principal", ladoALado ? 0.70 : 0.68, formCard, blocosLaterais);

        areaConteudo.getChildren().setAll(principal);
    }

    private SplitPane criarDivisoria(Orientation orientacao, String chave, double posicaoPadrao, Node a, Node b) {
        SplitPane sp = new SplitPane(a, b);
        sp.setOrientation(orientacao);
        sp.getStyleClass().add("painel-atender");
        sp.setDividerPositions(PREFS.getDouble("divisoria." + chave, posicaoPadrao));
        sp.getDividers().get(0).positionProperty().addListener((obs, antes, agora) ->
                PREFS.putDouble("divisoria." + chave, agora.doubleValue()));
        return sp;
    }

    private VBox construirFormulario() {
        VBox card = new VBox(14);
        card.setPadding(new Insets(24));
        card.setMinWidth(480);
        card.setStyle(ESTILO_CARD);

        tfNome = criarTextField("Nome do cliente", 200);
        tfTelefone = criarTextField("(11) 99999-9999", 170);

        tfTelefone.textProperty().addListener((obs, oldVal, newVal) -> {
            String formatado = Texto.formatarTelefone(newVal);
            if (!formatado.equals(newVal)) {
                tfTelefone.setText(formatado);
                tfTelefone.positionCaret(formatado.length());
            }
        });

        javafx.scene.image.ImageView btnWhatsApp = new javafx.scene.image.ImageView(
                new javafx.scene.image.Image(getClass().getResourceAsStream("/images/whatsapp.png"))
        );
        btnWhatsApp.setFitWidth(38);
        btnWhatsApp.setFitHeight(38);
        btnWhatsApp.setPreserveRatio(true);
        btnWhatsApp.setStyle("-fx-cursor: hand;");
        Tooltip.install(btnWhatsApp, new Tooltip("Abrir WhatsApp"));

        javafx.animation.ScaleTransition escalarCima = new javafx.animation.ScaleTransition(javafx.util.Duration.millis(150), btnWhatsApp);
        escalarCima.setToX(1.15);
        escalarCima.setToY(1.15);
        javafx.animation.ScaleTransition escalarBaixo = new javafx.animation.ScaleTransition(javafx.util.Duration.millis(150), btnWhatsApp);
        escalarBaixo.setToX(1.0);
        escalarBaixo.setToY(1.0);
        btnWhatsApp.setOnMouseEntered(e -> {
            escalarBaixo.stop();
            escalarCima.playFromStart();
        });
        btnWhatsApp.setOnMouseExited(e -> {
            escalarCima.stop();
            escalarBaixo.playFromStart();
        });
        Label lblAbrindo = new Label("Abrindo...");
        lblAbrindo.setStyle("-fx-font-size: 10px; -fx-text-fill: #27ae60; -fx-font-weight: bold;");
        lblAbrindo.setVisible(false);
        lblAbrindo.setMinWidth(60);
        lblAbrindo.setAlignment(Pos.CENTER);

        btnWhatsApp.setOnMouseClicked(e -> {
            if (!tfTelefone.getText().isBlank()) {
                try {
                    Sistema.abrirWhatsApp(tfTelefone.getText());

                    lblAbrindo.setVisible(true);
                    lblAbrindo.setOpacity(1.0);

                    javafx.animation.FadeTransition fade = new javafx.animation.FadeTransition(
                            javafx.util.Duration.millis(1200), lblAbrindo);
                    fade.setFromValue(1.0);
                    fade.setToValue(0.0);
                    fade.setDelay(javafx.util.Duration.millis(600));
                    fade.setOnFinished(ev -> lblAbrindo.setVisible(false));
                    fade.play();
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            }
        });

        VBox botaoComLegenda = new VBox(2, btnWhatsApp, lblAbrindo);
        botaoComLegenda.setAlignment(Pos.CENTER);

        HBox telefoneComBotao = new HBox(6, tfTelefone, botaoComLegenda);
        telefoneComBotao.setAlignment(Pos.TOP_LEFT);

        HBox linha1 = new HBox(12,
                criarCampo("👤 Cliente", tfNome),
                criarCampoFixo("📞 Telefone", telefoneComBotao, 250)
        );

        taAnotacao = new TextArea();
        taAnotacao.setWrapText(true);
        taAnotacao.setMinHeight(60);
        taAnotacao.setPrefHeight(PREFS.getDouble("anotacao.altura", 100));
        taAnotacao.setStyle(ESTILO_CAMPO);
        VBox campoAnotacao = criarCampo("📝 Anotação", taAnotacao);
        campoAnotacao.getChildren().add(criarAlcaRedimensionar(taAnotacao, "anotacao.altura"));

        cbTipo = new ComboBox<>();
        cbTipo.getItems().addAll(TipoPersonalizacao.values());
        cbTipo.setValue(TipoPersonalizacao.DTF);
        cbPagamento = new ComboBox<>();
        cbPagamento.getItems().addAll(StatusPagamento.values());
        cbPagamento.setPromptText("Selecione...");
        cbAtendente = new ComboBox<>();
        cbAtendente.getItems().addAll(ATENDENTES);
        cbAtendente.setPromptText("Selecione...");
        dpConfirmacao = new DatePicker(LocalDate.now());
        dpEntrega = new DatePicker();
        for (Control c : new Control[]{cbTipo, cbPagamento, cbAtendente, dpConfirmacao, dpEntrega}) {
            c.setMaxWidth(Double.MAX_VALUE);
            c.setPrefHeight(ALTURA_CAMPO);
            c.setStyle(ESTILO_COMBO);
        }

        HBox linha2 = new HBox(12,
                criarCampo("🎨 Personalização", cbTipo),
                criarCampo("💳 Pagamento", cbPagamento)
        );

        HBox linha3 = new HBox(12,
                criarCampo("📅 Confirmação", dpConfirmacao),
                criarCampo("📅 Entrega", dpEntrega)
        );

        tfValor = criarTextField("Ex: 65.00", 130);

        tbACombinar = new ToggleButton("A combinar");
        tbACombinar.setMinWidth(Region.USE_PREF_SIZE);
        tbACombinar.setPrefHeight(ALTURA_CAMPO);
        String estiloACombinar = "-fx-font-size: 14px; -fx-background-radius: 6; -fx-background-color: #ecf0f1; -fx-text-fill: #2c3e50;";
        String estiloACombinarMarcado = "-fx-font-size: 14px; -fx-background-radius: 6; -fx-background-color: #8e44ad; -fx-text-fill: white;";
        tbACombinar.setStyle(estiloACombinar);
        tbACombinar.selectedProperty().addListener((obs, oldVal, novoValor) -> {
            tfValor.setDisable(novoValor);
            if (novoValor) tfValor.clear();
            tbACombinar.setStyle(novoValor ? estiloACombinarMarcado : estiloACombinar);
            if (novoValor) {
                cbPagamento.setValue(StatusPagamento.PAGAR_NA_RETIRADA);
            }
            cbPagamento.setDisable(novoValor);
        });
        HBox linhaValorBotao = new HBox(6, tfValor, tbACombinar);
        linhaValorBotao.setAlignment(Pos.CENTER_LEFT);
        VBox campoValor = criarCampoFixo("💰 Valor (R$)", linhaValorBotao, 250);

        tfResta = criarTextField("Valor restante", 130);
        campoResta = criarCampoFixo("⚠ Resta (R$)", tfResta, 150);
        campoResta.setVisible(false);
        campoResta.setManaged(false);

        cbPagamento.setOnAction(e -> {
            boolean isParcial = cbPagamento.getValue() == StatusPagamento.PARCIAL;
            campoResta.setVisible(isParcial);
            campoResta.setManaged(isParcial);
        });

        HBox linha4 = new HBox(12,
                campoValor,
                campoResta,
                criarCampo("👩‍💼 Atendente", cbAtendente)
        );

        lblFeedback = new Label();
        lblFeedback.setStyle("-fx-font-size: 15px;");
        lblFeedback.setWrapText(true);

        Button btnSalvar = new Button("💾 Salvar Pedido");
        btnSalvar.setPrefWidth(240);
        btnSalvar.setPrefHeight(54);
        String estiloSalvar = "-fx-background-color: #27ae60; -fx-text-fill: white; " +
                "-fx-background-radius: 8; -fx-font-size: 17px; -fx-font-weight: bold;";
        String estiloSalvarHover = estiloSalvar.replace("#27ae60", "#1e8449");
        btnSalvar.setStyle(estiloSalvar);
        btnSalvar.setOnMouseEntered(e -> btnSalvar.setStyle(estiloSalvarHover));
        btnSalvar.setOnMouseExited(e -> btnSalvar.setStyle(estiloSalvar));

        Button btnSalvarRascunho = new Button("📝 Salvar Rascunho");
        btnSalvarRascunho.setPrefWidth(240);
        btnSalvarRascunho.setPrefHeight(54);
        btnSalvarRascunho.setStyle(
                "-fx-background-color: #7f8c8d; -fx-text-fill: white; " +
                        "-fx-background-radius: 8; -fx-font-size: 16px;"
        );

        btnSalvarRascunho.setOnAction(e -> {
            rascunhoDAO.salvar(montarRascunhoAtual());
            // Limpa o formulário: senão, ao sair do Atender, o mesmo conteúdo viraria outro rascunho.
            limparFormulario();
            carregarRascunhos();

            lblFeedback.setText("📝 Rascunho salvo! Para continuar, clique em \"Carregar\" nele.");
            lblFeedback.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 15px;");
        });

        btnSalvar.setOnAction(e -> {
            boolean valido = true;

            valido &= marcarCampo(tfNome, tfNome.getText() != null && !tfNome.getText().isBlank(), ESTILO_CAMPO, ESTILO_CAMPO_ERRO);
            valido &= marcarCampo(cbTipo, cbTipo.getValue() != null, ESTILO_COMBO, ESTILO_COMBO_ERRO);
            valido &= marcarCampo(cbPagamento, cbPagamento.getValue() != null, ESTILO_COMBO, ESTILO_COMBO_ERRO);
            valido &= marcarCampo(dpConfirmacao, dpConfirmacao.getValue() != null, ESTILO_COMBO, ESTILO_COMBO_ERRO);
            valido &= marcarCampo(dpEntrega, dpEntrega.getValue() != null, ESTILO_COMBO, ESTILO_COMBO_ERRO);
            valido &= marcarCampo(taAnotacao, taAnotacao.getText() != null && !taAnotacao.getText().isBlank(), ESTILO_CAMPO, ESTILO_CAMPO_ERRO);
            valido &= marcarCampo(tfValor, tbACombinar.isSelected() || (tfValor.getText() != null && !tfValor.getText().isBlank()), ESTILO_CAMPO, ESTILO_CAMPO_ERRO);

            if (!valido) {
                lblFeedback.setText("⚠ Preencha os campos obrigatórios destacados em vermelho.");
                lblFeedback.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 15px;");
                return;
            }
            String destinatarioDemanda = tbMarco.isSelected() ? "MARCO" : tbSimone.isSelected() ? "SIMONE" : null;

            PedidoController.ResultadoSalvar resultado = pedidoController.salvarPedido(
                    tfNome.getText(),
                    tfTelefone.getText(),
                    taAnotacao.getText(),
                    cbTipo.getValue(),
                    dpConfirmacao.getValue(),
                    dpEntrega.getValue(),
                    cbPagamento.getValue(),
                    tfValor.getText(),
                    tbACombinar.isSelected(),
                    tfResta.getText(),
                    cbAtendente.getValue(),
                    taDemanda.getText(),
                    destinatarioDemanda
            );

            if (!resultado.sucesso) {
                lblFeedback.setText(resultado.mensagem);
                lblFeedback.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 15px;");
                return;
            }

            limparFormulario();
            lblFeedback.setText(resultado.mensagem);
            lblFeedback.setStyle("-fx-text-fill: #27ae60; -fx-font-size: 15px;");
        });

        HBox botaoBox = new HBox(12, btnSalvar, btnSalvarRascunho);
        botaoBox.setAlignment(Pos.CENTER_LEFT);
        VBox.setMargin(botaoBox, new Insets(6, 0, 0, 0));

        card.getChildren().addAll(linha1, campoAnotacao, linha2, linha3, linha4, botaoBox, lblFeedback);
        return card;
    }

    /**
     * Alça embaixo de um campo: clicar e arrastar para cima/baixo muda a altura dele,
     * como na borda de uma janela. A altura escolhida fica salva neste computador.
     */
    private Node criarAlcaRedimensionar(Region alvo, String chavePref) {
        Region risco = new Region();
        risco.setPrefSize(46, 4);
        risco.setMaxSize(46, 4);
        risco.setStyle("-fx-background-color: #bdc3c7; -fx-background-radius: 2;");

        StackPane alca = new StackPane(risco);
        alca.setPrefHeight(10);
        alca.setMaxWidth(Double.MAX_VALUE);
        alca.setCursor(Cursor.V_RESIZE);
        Tooltip.install(alca, new Tooltip("Arraste para mudar a altura"));
        alca.setOnMouseEntered(e -> risco.setStyle("-fx-background-color: #2980b9; -fx-background-radius: 2;"));
        alca.setOnMouseExited(e -> risco.setStyle("-fx-background-color: #bdc3c7; -fx-background-radius: 2;"));

        double[] inicio = new double[2]; // {y do mouse, altura}
        alca.setOnMousePressed(e -> {
            inicio[0] = e.getScreenY();
            inicio[1] = alvo.getHeight();
        });
        alca.setOnMouseDragged(e -> {
            double nova = Math.max(alvo.getMinHeight(), Math.min(600, inicio[1] + e.getScreenY() - inicio[0]));
            alvo.setPrefHeight(nova);
        });
        alca.setOnMouseReleased(e -> PREFS.putDouble(chavePref, alvo.getPrefHeight()));
        VBox.setMargin(alca, new Insets(-4, 0, 0, 0));
        return alca;
    }

    private VBox construirCardRascunhos() {
        VBox card = new VBox(10);
        card.setPadding(new Insets(18));
        card.setMinWidth(240);
        card.setMinHeight(130);
        card.setAlignment(Pos.TOP_LEFT);
        card.setStyle(ESTILO_CARD);

        // Ícone de aviso — triângulo laranja com "!" vazado
        StackPane iconeAviso = new StackPane();
        iconeAviso.setPrefSize(28, 26);

        javafx.scene.shape.Polygon triangulo = new javafx.scene.shape.Polygon();
        triangulo.getPoints().addAll(14.0, 0.0, 28.0, 26.0, 0.0, 26.0);
        triangulo.setFill(javafx.scene.paint.Color.web("#e67e22"));

        Label exclamacao = new Label("!");
        exclamacao.setStyle(
                "-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold; " +
                        "-fx-font-family: 'Arial'; -fx-effect: none;"
        );
        exclamacao.setTranslateY(3);

        iconeAviso.getChildren().addAll(triangulo, exclamacao);

        lblAvisoRascunho = new Label("rascunho(s) pendente(s)");
        lblAvisoRascunho.setStyle("-fx-font-size: 13px; -fx-text-fill: #e67e22; -fx-font-weight: bold;");

        HBox avisoBox = new HBox(6, iconeAviso, lblAvisoRascunho);
        avisoBox.setAlignment(Pos.CENTER_LEFT);
        avisoBox.setVisible(false);
        avisoBox.setManaged(false);
        avisoBox.setPadding(new Insets(4, 10, 4, 10));
        avisoBox.setMaxWidth(Double.MAX_VALUE);
        avisoBox.setStyle(
                "-fx-background-color: #fef5e7; -fx-background-radius: 6; " +
                        "-fx-border-color: #e67e22; -fx-border-radius: 6; -fx-border-width: 1;"
        );

        Label lblRascunhosTitulo = new Label("📝 Rascunhos salvos");
        lblRascunhosTitulo.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        listaRascunhos = new VBox(8);
        ScrollPane scrollRascunhos = new ScrollPane(listaRascunhos);
        scrollRascunhos.setFitToWidth(true);
        scrollRascunhos.setStyle("-fx-background-color: transparent; -fx-background: white;");
        VBox.setVgrow(scrollRascunhos, Priority.ALWAYS);

        card.getChildren().addAll(avisoBox, lblRascunhosTitulo, scrollRascunhos);
        return card;
    }

    private VBox construirCardDemanda() {
        VBox card = new VBox(10);
        card.setPadding(new Insets(18));
        card.setMinWidth(240);
        card.setMinHeight(150);
        card.setAlignment(Pos.TOP_LEFT);
        card.setStyle(ESTILO_CARD);

        Label lblDemandaTitulo = new Label("📢 Demandar (opcional)");
        lblDemandaTitulo.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        taDemanda = new TextArea();
        taDemanda.setPromptText("Escreva a demanda relacionada a este pedido...");
        taDemanda.setPrefRowCount(3);
        taDemanda.setMinHeight(50);
        taDemanda.setWrapText(true);
        taDemanda.setStyle(
                "-fx-font-size: 14px; -fx-background-radius: 6; " +
                        "-fx-border-color: #dcdde1; -fx-border-radius: 6;"
        );
        VBox.setVgrow(taDemanda, Priority.ALWAYS);

        tbMarco = new ToggleButton("Marco");
        tbSimone = new ToggleButton("Simone");
        ToggleGroup grupoDestinatario = new ToggleGroup();
        tbMarco.setToggleGroup(grupoDestinatario);
        tbSimone.setToggleGroup(grupoDestinatario);
        for (ToggleButton tb : new ToggleButton[]{tbMarco, tbSimone}) {
            tb.setStyle("-fx-font-size: 14px;");
            tb.setPrefHeight(36);
            tb.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(tb, Priority.ALWAYS);
        }

        Label lblPara = new Label("Para:");
        lblPara.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        HBox linhaDestinatarios = new HBox(8, lblPara, tbMarco, tbSimone);
        linhaDestinatarios.setAlignment(Pos.CENTER_LEFT);

        card.getChildren().addAll(lblDemandaTitulo, taDemanda, linhaDestinatarios);
        return card;
    }

    private boolean marcarCampo(Control campo, boolean ok, String estiloOk, String estiloErro) {
        campo.setStyle(ok ? estiloOk : estiloErro);
        return ok;
    }

    private void carregarRascunhos() {
        listaRascunhos.getChildren().clear();
        List<RascunhoPedido> rascunhos = rascunhoDAO.listarTodos();

        HBox avisoBox = (HBox) lblAvisoRascunho.getParent();
        avisoBox.setVisible(!rascunhos.isEmpty());
        avisoBox.setManaged(!rascunhos.isEmpty());
        lblAvisoRascunho.setText(rascunhos.size() + " rascunho(s) pendente(s)");

        if (rascunhos.isEmpty()) {
            Label vazio = new Label("Nenhum rascunho salvo.");
            vazio.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 13px;");
            listaRascunhos.getChildren().add(vazio);
            return;
        }

        for (RascunhoPedido r : rascunhos) {
            listaRascunhos.getChildren().add(criarCardRascunho(r));
        }
    }

    private HBox criarCardRascunho(RascunhoPedido r) {
        HBox card = new HBox(10);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(10));
        card.setStyle(
                "-fx-background-color: #f8f9fa; -fx-background-radius: 6; " +
                        "-fx-border-color: #dcdde1; -fx-border-radius: 6;"
        );

        String nome = (r.getClienteNome() == null || r.getClienteNome().isBlank())
                ? "(sem nome)" : r.getClienteNome();

        Label lblNome = new Label("👤 " + nome);
        lblNome.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        lblNome.setWrapText(true);

        VBox info = new VBox(2, lblNome);
        if (r.getDataEntrega() != null && !r.getDataEntrega().isBlank()) {
            String entrega = r.getDataEntrega();
            try {
                entrega = LocalDate.parse(entrega).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            } catch (Exception ignored) {
            }
            Label lblEntrega = new Label("📅 entrega: " + entrega);
            lblEntrega.setStyle("-fx-font-size: 12px; -fx-text-fill: #7f8c8d;");
            info.getChildren().add(lblEntrega);
        }
        info.setMinWidth(0);
        HBox.setHgrow(info, Priority.ALWAYS);

        Button btnCarregar = new Button("📂 Carregar");
        btnCarregar.setMinWidth(Region.USE_PREF_SIZE);
        btnCarregar.setStyle(
                "-fx-background-color: #3498db; -fx-text-fill: white; " +
                        "-fx-background-radius: 5; -fx-font-size: 12px;"
        );
        btnCarregar.setOnAction(e -> carregarRascunhoNoFormulario(r));

        Button btnExcluir = new Button("🗑 Excluir");
        btnExcluir.setMinWidth(Region.USE_PREF_SIZE);
        btnExcluir.setStyle(
                "-fx-background-color: #e74c3c; -fx-text-fill: white; " +
                        "-fx-background-radius: 5; -fx-font-size: 12px;"
        );
        btnExcluir.setOnAction(e -> {
            rascunhoDAO.deletar(r.getId());
            carregarRascunhos();
        });

        card.getChildren().addAll(info, btnCarregar, btnExcluir);
        return card;
    }

    private void carregarRascunhoNoFormulario(RascunhoPedido r) {
        // Se já tem algo sendo digitado, salva como rascunho antes de sobrescrever
        if (temConteudo()) {
            rascunhoDAO.salvar(montarRascunhoAtual());
        }
        limparFormulario();

        tfNome.setText(r.getClienteNome() != null ? r.getClienteNome() : "");
        tfTelefone.setText(r.getClienteTelefone() != null ? r.getClienteTelefone() : "");
        taAnotacao.setText(r.getAnotacao() != null ? r.getAnotacao() : "");

        if (r.getTipoPersonalizacao() != null) {
            try {
                cbTipo.setValue(TipoPersonalizacao.valueOf(r.getTipoPersonalizacao()));
            } catch (Exception ex) {
                cbTipo.setValue(null);
            }
        }

        if (r.getStatusPagamento() != null) {
            try {
                cbPagamento.setValue(StatusPagamento.valueOf(r.getStatusPagamento()));
                boolean isParcial = cbPagamento.getValue() == StatusPagamento.PARCIAL;
                campoResta.setVisible(isParcial);
                campoResta.setManaged(isParcial);
            } catch (Exception ex) {
                cbPagamento.setValue(null);
            }
        }

        if (r.getDataConfirmacao() != null && !r.getDataConfirmacao().isBlank()) {
            try {
                dpConfirmacao.setValue(LocalDate.parse(r.getDataConfirmacao()));
            } catch (Exception ignored) {
            }
        }
        if (r.getDataEntrega() != null && !r.getDataEntrega().isBlank()) {
            try {
                dpEntrega.setValue(LocalDate.parse(r.getDataEntrega()));
            } catch (Exception ignored) {
            }
        }

        tfValor.setText(r.getValor() != null ? r.getValor() : "");
        tfResta.setText(r.getResta() != null ? r.getResta() : "");
        cbAtendente.setValue(r.getAtendente());
        taDemanda.setText(r.getDemandaTexto() != null ? r.getDemandaTexto() : "");
        tbMarco.setSelected("MARCO".equals(r.getDemandaDestinatario()));
        tbSimone.setSelected("SIMONE".equals(r.getDemandaDestinatario()));

        rascunhoDAO.deletar(r.getId());
        carregarRascunhos();
    }

    private boolean temConteudo() {
        return !tfNome.getText().isBlank() || !taAnotacao.getText().isBlank() || !taDemanda.getText().isBlank();
    }

    private void limparFormulario() {
        tfNome.clear();
        tfTelefone.clear();
        taAnotacao.clear();
        cbTipo.setValue(null);
        dpConfirmacao.setValue(LocalDate.now());
        dpEntrega.setValue(null);
        tfValor.clear();
        tbACombinar.setSelected(false);
        tfValor.setDisable(false);
        tfResta.clear();
        cbPagamento.setValue(null);
        cbAtendente.setValue(null);
        campoResta.setVisible(false);
        campoResta.setManaged(false);
        taDemanda.clear();
        tbMarco.setSelected(false);
        tbSimone.setSelected(false);
        tfNome.setStyle(ESTILO_CAMPO);
        cbTipo.setStyle(ESTILO_COMBO);
        cbPagamento.setStyle(ESTILO_COMBO);
        dpConfirmacao.setStyle(ESTILO_COMBO);
        dpEntrega.setStyle(ESTILO_COMBO);
        taAnotacao.setStyle(ESTILO_CAMPO);
        tfValor.setStyle(ESTILO_CAMPO);
    }

    private VBox criarCampo(String labelTexto, Node campo) {
        Label lbl = new Label(labelTexto);
        lbl.setStyle(ESTILO_ROTULO);
        VBox box = new VBox(6, lbl, campo);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private VBox criarCampoFixo(String labelTexto, Node campo, double largura) {
        Label lbl = new Label(labelTexto);
        lbl.setStyle(ESTILO_ROTULO);
        VBox box = new VBox(6, lbl, campo);
        box.setPrefWidth(largura);
        box.setMinWidth(largura);
        box.setMaxWidth(largura);
        return box;
    }

    private TextField criarTextField(String prompt, double largura) {
        TextField tf = new TextField();
        tf.setPromptText(prompt);
        tf.setPrefWidth(largura);
        tf.setPrefHeight(ALTURA_CAMPO);
        tf.setStyle(ESTILO_CAMPO);
        return tf;
    }

    private RascunhoPedido montarRascunhoAtual() {
        RascunhoPedido r = new RascunhoPedido();
        r.setClienteNome(tfNome.getText().trim());
        r.setClienteTelefone(tfTelefone.getText().trim());
        r.setAnotacao(taAnotacao.getText().trim());
        r.setTipoPersonalizacao(cbTipo.getValue() != null ? cbTipo.getValue().name() : null);
        r.setDataConfirmacao(dpConfirmacao.getValue() != null ? dpConfirmacao.getValue().format(fmtSql) : null);
        r.setDataEntrega(dpEntrega.getValue() != null ? dpEntrega.getValue().format(fmtSql) : null);
        r.setValor(tfValor.getText().trim());
        r.setStatusPagamento(cbPagamento.getValue() != null ? cbPagamento.getValue().name() : null);
        r.setResta(tfResta.getText().trim());
        r.setAtendente(cbAtendente.getValue());
        r.setDemandaTexto(taDemanda.getText().trim());
        r.setDemandaDestinatario(tbMarco.isSelected() ? "MARCO" : tbSimone.isSelected() ? "SIMONE" : null);
        return r;
    }

    public void salvarRascunhoAutomatico() {
        if (temConteudo()) {
            rascunhoDAO.salvar(montarRascunhoAtual());
        }
    }

    public VBox getView() {
        return root;
    }
}

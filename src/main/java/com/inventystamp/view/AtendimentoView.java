package com.inventystamp.view;

import com.inventystamp.controller.PedidoController;
import com.inventystamp.dao.RascunhoDAO;
import com.inventystamp.model.*;
import com.inventystamp.util.Sistema;
import com.inventystamp.util.Texto;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

public class AtendimentoView {

    public static final List<String> ATENDENTES = List.of("Kennia", "Pedro", "Bia", "Marco");

    /** Abaixo desta largura, Rascunhos e Demanda vão para baixo do formulário. */
    private static final double LARGURA_MODO_LADO_A_LADO = 1100;

    private static final String ESTILO_CAMPO = "-fx-font-size: 14px; -fx-background-radius: 6; -fx-border-color: #dcdde1; -fx-border-radius: 6;";
    private static final String ESTILO_CAMPO_ERRO = "-fx-font-size: 14px; -fx-background-radius: 6; -fx-border-color: #e74c3c; -fx-border-radius: 6; -fx-border-width: 2;";
    private static final String ESTILO_COMBO = "-fx-font-size: 14px;";
    private static final String ESTILO_COMBO_ERRO = "-fx-font-size: 14px; -fx-border-color: #e74c3c; -fx-border-width: 2; -fx-border-radius: 4;";
    private static final String ESTILO_CARD = "-fx-background-color: white; -fx-background-radius: 10; " +
            "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.1), 10, 0, 0, 3);";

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

    private VBox formCard, rascunhosCard, demandaCard;
    private StackPane areaConteudo;
    private Boolean modoLadoALado; // null = ainda não organizado

    public AtendimentoView() {
        construir();
    }

    private void construir() {
        root = new VBox(16);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color: #e8eaed;");

        Label titulo = new Label("🎧 Novo Pedido");
        titulo.setStyle("-fx-font-size: 24px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        formCard = construirFormulario();
        rascunhosCard = construirCardRascunhos();
        demandaCard = construirCardDemanda();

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

    /**
     * Tela larga: formulário à esquerda e, à direita, Rascunhos e Demanda ocupando a altura toda.
     * Tela estreita: Rascunhos e Demanda lado a lado embaixo do formulário.
     */
    private void organizarLayout(boolean ladoALado) {
        if (modoLadoALado != null && modoLadoALado == ladoALado) return;
        modoLadoALado = ladoALado;

        if (ladoALado) {
            VBox colunaLateral = new VBox(20, rascunhosCard, demandaCard);
            colunaLateral.setMinWidth(340);
            VBox.setVgrow(rascunhosCard, Priority.ALWAYS);
            VBox.setVgrow(demandaCard, Priority.ALWAYS);
            HBox.setHgrow(colunaLateral, Priority.ALWAYS);
            HBox.setHgrow(formCard, Priority.ALWAYS);
            formCard.setMaxWidth(900);
            HBox linha = new HBox(20, formCard, colunaLateral);
            areaConteudo.getChildren().setAll(linha);
        } else {
            HBox linhaInferior = new HBox(20, rascunhosCard, demandaCard);
            HBox.setHgrow(rascunhosCard, Priority.ALWAYS);
            HBox.setHgrow(demandaCard, Priority.ALWAYS);
            rascunhosCard.setPrefWidth(0);
            demandaCard.setPrefWidth(0);
            formCard.setMaxWidth(Double.MAX_VALUE);
            VBox coluna = new VBox(20, formCard, linhaInferior);
            VBox.setVgrow(formCard, Priority.ALWAYS);
            areaConteudo.getChildren().setAll(coluna);
        }
    }

    private VBox construirFormulario() {
        VBox card = new VBox(14);
        card.setPadding(new Insets(24));
        card.setMinWidth(520);
        card.setPrefWidth(680);
        card.setStyle(ESTILO_CARD);

        tfNome = criarTextField("Nome do cliente", 200);
        tfTelefone = criarTextField("(11) 99999-9999", 150);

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
        btnWhatsApp.setFitWidth(32);
        btnWhatsApp.setFitHeight(32);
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
                criarCampoFixo("📞 Telefone", telefoneComBotao, 220)
        );

        taAnotacao = new TextArea();
        taAnotacao.setPrefRowCount(5);
        taAnotacao.setMinHeight(110);
        taAnotacao.setWrapText(true);
        taAnotacao.setStyle(ESTILO_CAMPO);
        VBox campoAnotacao = criarCampo("📝 Anotação", taAnotacao);
        VBox.setVgrow(taAnotacao, Priority.ALWAYS);
        VBox.setVgrow(campoAnotacao, Priority.ALWAYS);

        cbTipo = new ComboBox<>();
        cbTipo.getItems().addAll(TipoPersonalizacao.values());
        cbTipo.setValue(TipoPersonalizacao.DTF);
        cbTipo.setMaxWidth(Double.MAX_VALUE);
        cbTipo.setStyle(ESTILO_COMBO);

        cbPagamento = new ComboBox<>();
        cbPagamento.getItems().addAll(StatusPagamento.values());
        cbPagamento.setPromptText("Selecione...");
        cbPagamento.setMaxWidth(Double.MAX_VALUE);
        cbPagamento.setStyle(ESTILO_COMBO);

        HBox linha2 = new HBox(12,
                criarCampo("🎨 Personalização", cbTipo),
                criarCampo("💳 Pagamento", cbPagamento)
        );

        dpConfirmacao = new DatePicker(LocalDate.now());
        dpConfirmacao.setMaxWidth(Double.MAX_VALUE);
        dpConfirmacao.setStyle(ESTILO_COMBO);

        dpEntrega = new DatePicker();
        dpEntrega.setMaxWidth(Double.MAX_VALUE);
        dpEntrega.setStyle(ESTILO_COMBO);

        HBox linha3 = new HBox(12,
                criarCampo("📅 Confirmação", dpConfirmacao),
                criarCampo("📅 Entrega", dpEntrega)
        );

        tfValor = criarTextField("Ex: 65.00", 110);

        tbACombinar = new ToggleButton("A combinar");
        tbACombinar.setMinWidth(Region.USE_PREF_SIZE);
        tbACombinar.setStyle(
                "-fx-font-size: 12px; -fx-background-radius: 6; " +
                        "-fx-background-color: #ecf0f1; -fx-text-fill: #2c3e50;"
        );
        tbACombinar.selectedProperty().addListener((obs, oldVal, novoValor) -> {
            tfValor.setDisable(novoValor);
            if (novoValor) tfValor.clear();
            tbACombinar.setStyle(novoValor
                    ? "-fx-font-size: 12px; -fx-background-radius: 6; -fx-background-color: #8e44ad; -fx-text-fill: white;"
                    : "-fx-font-size: 12px; -fx-background-radius: 6; -fx-background-color: #ecf0f1; -fx-text-fill: #2c3e50;"
            );

            if (novoValor) {
                cbPagamento.setValue(StatusPagamento.PAGAR_NA_RETIRADA);
            }
            cbPagamento.setDisable(novoValor);
        });
        HBox linhaValorBotao = new HBox(6, tfValor, tbACombinar);
        linhaValorBotao.setAlignment(Pos.CENTER_LEFT);
        VBox campoValor = criarCampoFixo("💰 Valor (R$)", linhaValorBotao, 220);

        tfResta = criarTextField("Valor restante", 120);
        campoResta = criarCampoFixo("⚠ Resta (R$)", tfResta, 140);
        campoResta.setVisible(false);
        campoResta.setManaged(false);

        cbPagamento.setOnAction(e -> {
            boolean isParcial = cbPagamento.getValue() == StatusPagamento.PARCIAL;
            campoResta.setVisible(isParcial);
            campoResta.setManaged(isParcial);
        });

        cbAtendente = new ComboBox<>();
        cbAtendente.getItems().addAll(ATENDENTES);
        cbAtendente.setPromptText("Selecione...");
        cbAtendente.setMaxWidth(Double.MAX_VALUE);
        cbAtendente.setStyle(ESTILO_COMBO);

        HBox linha4 = new HBox(12,
                campoValor,
                campoResta,
                criarCampo("👩‍💼 Atendente", cbAtendente)
        );

        Label lblFeedback = new Label();
        lblFeedback.setStyle("-fx-font-size: 14px;");
        lblFeedback.setWrapText(true);

        Button btnSalvar = new Button("💾 Salvar Pedido");
        btnSalvar.setPrefWidth(200);
        btnSalvar.setPrefHeight(44);
        String estiloSalvar = "-fx-background-color: #27ae60; -fx-text-fill: white; " +
                "-fx-background-radius: 8; -fx-font-size: 15px; -fx-font-weight: bold;";
        String estiloSalvarHover = "-fx-background-color: #1e8449; -fx-text-fill: white; " +
                "-fx-background-radius: 8; -fx-font-size: 15px; -fx-font-weight: bold;";
        btnSalvar.setStyle(estiloSalvar);
        btnSalvar.setOnMouseEntered(e -> btnSalvar.setStyle(estiloSalvarHover));
        btnSalvar.setOnMouseExited(e -> btnSalvar.setStyle(estiloSalvar));

        Button btnSalvarRascunho = new Button("📝 Salvar Rascunho");
        btnSalvarRascunho.setPrefWidth(200);
        btnSalvarRascunho.setPrefHeight(44);
        btnSalvarRascunho.setStyle(
                "-fx-background-color: #7f8c8d; -fx-text-fill: white; " +
                        "-fx-background-radius: 8; -fx-font-size: 14px;"
        );

        btnSalvarRascunho.setOnAction(e -> {
            rascunhoDAO.salvar(montarRascunhoAtual());
            carregarRascunhos();

            lblFeedback.setText("📝 Rascunho salvo!");
            lblFeedback.setStyle("-fx-text-fill: #7f8c8d; -fx-font-size: 14px;");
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
                lblFeedback.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 14px;");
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
                lblFeedback.setStyle("-fx-text-fill: #e74c3c; -fx-font-size: 14px;");
                return;
            }

            limparFormulario();
            lblFeedback.setText(resultado.mensagem);
            lblFeedback.setStyle("-fx-text-fill: #27ae60; -fx-font-size: 14px;");
        });

        HBox botaoBox = new HBox(10, btnSalvar, btnSalvarRascunho);
        botaoBox.setAlignment(Pos.CENTER_LEFT);
        VBox.setMargin(botaoBox, new Insets(6, 0, 0, 0));

        card.getChildren().addAll(linha1, campoAnotacao, linha2, linha3, linha4, botaoBox, lblFeedback);
        return card;
    }

    private VBox construirCardRascunhos() {
        VBox card = new VBox(12);
        card.setPadding(new Insets(24));
        card.setMinWidth(300);
        card.setMinHeight(200);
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
        lblRascunhosTitulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        listaRascunhos = new VBox(8);
        ScrollPane scrollRascunhos = new ScrollPane(listaRascunhos);
        scrollRascunhos.setFitToWidth(true);
        scrollRascunhos.setStyle("-fx-background-color: transparent; -fx-background: white;");
        VBox.setVgrow(scrollRascunhos, Priority.ALWAYS);

        card.getChildren().addAll(avisoBox, lblRascunhosTitulo, scrollRascunhos);
        return card;
    }

    private VBox construirCardDemanda() {
        VBox card = new VBox(12);
        card.setPadding(new Insets(24));
        card.setMinWidth(300);
        card.setMinHeight(220);
        card.setAlignment(Pos.TOP_LEFT);
        card.setStyle(ESTILO_CARD);

        Label lblDemandaTitulo = new Label("📢 Demandar (opcional)");
        lblDemandaTitulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");

        taDemanda = new TextArea();
        taDemanda.setPromptText("Escreva a demanda relacionada a este pedido...");
        taDemanda.setPrefRowCount(4);
        taDemanda.setMinHeight(90);
        taDemanda.setWrapText(true);
        taDemanda.setStyle(
                "-fx-font-size: 13px; -fx-background-radius: 6; " +
                        "-fx-border-color: #dcdde1; -fx-border-radius: 6;"
        );
        VBox.setVgrow(taDemanda, Priority.ALWAYS);

        tbMarco = new ToggleButton("Marco");
        tbSimone = new ToggleButton("Simone");
        ToggleGroup grupoDestinatario = new ToggleGroup();
        tbMarco.setToggleGroup(grupoDestinatario);
        tbSimone.setToggleGroup(grupoDestinatario);
        for (ToggleButton tb : new ToggleButton[]{tbMarco, tbSimone}) {
            tb.setStyle("-fx-font-size: 13px;");
            tb.setPrefHeight(34);
            tb.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(tb, Priority.ALWAYS);
        }

        Label lblPara = new Label("Para:");
        lblPara.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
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
        boolean temConteudoAtual = !tfNome.getText().isBlank() || !taAnotacao.getText().isBlank() || !taDemanda.getText().isBlank();
        if (temConteudoAtual) {
            rascunhoDAO.salvar(montarRascunhoAtual());
        }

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

    private VBox criarCampo(String labelTexto, javafx.scene.Node campo) {
        Label lbl = new Label(labelTexto);
        lbl.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
        VBox box = new VBox(6, lbl, campo);
        HBox.setHgrow(box, Priority.ALWAYS);
        return box;
    }

    private VBox criarCampoFixo(String labelTexto, javafx.scene.Node campo, double largura) {
        Label lbl = new Label(labelTexto);
        lbl.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #2c3e50;");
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
        tf.setPrefHeight(38);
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
        boolean temConteudo = !tfNome.getText().isBlank() || !taAnotacao.getText().isBlank() || !taDemanda.getText().isBlank();
        if (temConteudo) {
            rascunhoDAO.salvar(montarRascunhoAtual());
        }
    }

    public VBox getView() {
        return root;
    }
}

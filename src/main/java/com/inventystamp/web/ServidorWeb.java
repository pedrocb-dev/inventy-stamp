package com.inventystamp.web;

import com.inventystamp.dao.DemandaWebDAO;
import com.inventystamp.model.DemandaPedido;
import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Servidor web de demandas (fase 1): página SOMENTE LEITURA para o celular,
 * dentro da rede local da loja.
 *
 * É um programa separado do app desktop. Executar com:
 *   java -cp inventy-stamp.jar com.inventystamp.web.ServidorWeb
 *
 * Rotas (qualquer outra resposta é 404; métodos diferentes de GET, e de POST
 * em /login, recebem 405):
 *   GET  /                página de demandas (exige sessão)
 *   GET  /login           formulário do código de acesso
 *   POST /login           confere o código e cria a sessão
 *   GET  /sair            encerra a sessão
 *   GET  /api/demandas    lista em JSON (exige sessão); ?destinatario=NOME
 *   GET  arquivos fixos   estilo.css, app.js, manifest e ícones
 */
public final class ServidorWeb {

    private static final DateTimeFormatter FORMATO_LOG = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final int TAMANHO_MAXIMO_FORMULARIO = 1024;
    private static final int TAMANHO_MAXIMO_CONSULTA = 200;
    private static final int THREADS = 4;

    /** Content-Security-Policy: só arquivos do próprio servidor, sem scripts inline, sem frames. */
    private static final String CSP = "default-src 'none'; script-src 'self'; style-src 'self'; "
            + "img-src 'self'; connect-src 'self'; manifest-src 'self'; form-action 'self'; "
            + "frame-ancestors 'none'; base-uri 'none'";

    private record Arquivo(byte[] conteudo, String tipo) {
    }

    private final ConfiguracaoWeb cfg;
    private final ControleAcesso acesso;
    private final DemandaWebDAO dao = new DemandaWebDAO();
    private final Map<String, Arquivo> arquivosPublicos = new HashMap<>();
    private final byte[] paginaDemandas;
    private final String modeloLogin;

    private ServidorWeb(ConfiguracaoWeb cfg) throws IOException {
        this.cfg = cfg;
        this.acesso = new ControleAcesso(cfg);
        arquivosPublicos.put("/estilo.css", new Arquivo(recurso("estilo.css"), "text/css; charset=utf-8"));
        arquivosPublicos.put("/app.js", new Arquivo(recurso("app.js"), "text/javascript; charset=utf-8"));
        arquivosPublicos.put("/manifest.webmanifest",
                new Arquivo(recurso("manifest.webmanifest"), "application/manifest+json; charset=utf-8"));
        arquivosPublicos.put("/icone-180.png", new Arquivo(recurso("icone-180.png"), "image/png"));
        arquivosPublicos.put("/icone-192.png", new Arquivo(recurso("icone-192.png"), "image/png"));
        arquivosPublicos.put("/icone-512.png", new Arquivo(recurso("icone-512.png"), "image/png"));
        this.paginaDemandas = recurso("index.html");
        this.modeloLogin = new String(recurso("login.html"), StandardCharsets.UTF_8);
    }

    public static void main(String[] args) {
        // Limites do servidor HTTP embutido (segundos / quantidade), caso não tenham sido definidos.
        System.setProperty("sun.net.httpserver.maxReqTime",
                System.getProperty("sun.net.httpserver.maxReqTime", "15"));
        System.setProperty("sun.net.httpserver.maxRspTime",
                System.getProperty("sun.net.httpserver.maxRspTime", "30"));
        System.setProperty("sun.net.httpserver.maxReqHeaders",
                System.getProperty("sun.net.httpserver.maxReqHeaders", "60"));

        ConfiguracaoWeb cfg;
        try {
            cfg = ConfiguracaoWeb.carregar();
        } catch (IllegalStateException e) {
            registrar("NÃO INICIADO: " + e.getMessage() + " Veja config.exemplo.properties.");
            System.exit(1);
            return;
        }

        try {
            new DemandaWebDAO().testarConexao();
            registrar("Banco de dados respondeu.");
        } catch (SQLException e) {
            registrarErro("AVISO: o banco não respondeu agora; a página vai mostrar erro até ele voltar.", e);
        }

        try {
            ServidorWeb servidor = new ServidorWeb(cfg);
            HttpServer http = HttpServer.create(
                    new InetSocketAddress(InetAddress.getByName(cfg.endereco), cfg.porta), 50);
            http.createContext("/", servidor::atender);
            ExecutorService threads = Executors.newFixedThreadPool(THREADS);
            http.setExecutor(threads);
            http.start();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                http.stop(1);
                threads.shutdown();
            }));
            registrar("Servidor de demandas iniciado na porta " + cfg.porta
                    + " (destinatários: " + String.join(", ", cfg.destinatarios) + ").");
        } catch (IOException e) {
            registrarErro("NÃO INICIADO: não foi possível abrir a porta " + cfg.porta
                    + " (ela já está em uso, ou o endereço em web.endereco não existe neste computador).", e);
            System.exit(1);
        }
    }

    // ------------------------------------------------------------------
    // Roteamento
    // ------------------------------------------------------------------

    private void atender(HttpExchange ex) {
        try {
            cabecalhosDeSeguranca(ex.getResponseHeaders());
            String metodo = ex.getRequestMethod();
            String caminho = ex.getRequestURI().getRawPath();

            if ("/login".equals(caminho)) {
                if ("GET".equals(metodo)) {
                    mostrarLogin(ex);
                } else if ("POST".equals(metodo)) {
                    receberLogin(ex);
                } else {
                    metodoNaoPermitido(ex, "GET, POST");
                }
                return;
            }
            if (!"GET".equals(metodo)) {
                metodoNaoPermitido(ex, "GET");
                return;
            }

            switch (caminho) {
                case "/" -> paginaPrincipal(ex);
                case "/api/demandas" -> apiDemandas(ex);
                case "/sair" -> sair(ex);
                default -> {
                    Arquivo arquivo = arquivosPublicos.get(caminho);
                    if (arquivo != null) {
                        enviar(ex, 200, arquivo.tipo(), arquivo.conteudo());
                    } else {
                        enviarTexto(ex, 404, "Página não encontrada.");
                    }
                }
            }
        } catch (Throwable t) {
            // Detalhes só no console do servidor; o navegador recebe uma mensagem genérica.
            registrarErro("Erro ao atender " + ex.getRequestMethod() + " " + ex.getRequestURI().getRawPath(), t);
            if (ex.getResponseCode() == -1) {
                try {
                    enviarTexto(ex, 500, "Erro interno. Tente novamente em instantes.");
                } catch (IOException ignorada) {
                    // conexão já caiu
                }
            }
        } finally {
            ex.close();
        }
    }

    private void paginaPrincipal(HttpExchange ex) throws IOException {
        if (!logado(ex)) {
            redirecionar(ex, "/login");
            return;
        }
        enviar(ex, 200, "text/html; charset=utf-8", paginaDemandas);
    }

    private void mostrarLogin(HttpExchange ex) throws IOException {
        if (logado(ex)) {
            redirecionar(ex, "/");
            return;
        }
        enviarLogin(ex, 200, "");
    }

    private void receberLogin(HttpExchange ex) throws IOException {
        if (!mesmaOrigem(ex)) {
            registrar("POST /login recusado (outra origem) de " + ip(ex));
            enviarTexto(ex, 403, "Acesso negado.");
            return;
        }
        byte[] corpo = lerCorpo(ex);
        if (corpo == null) {
            enviarTexto(ex, 413, "Dados grandes demais.");
            return;
        }
        String codigo = campoDoFormulario(new String(corpo, StandardCharsets.UTF_8), "codigo");

        String ip = ip(ex);
        ControleAcesso.Resultado r = acesso.tentarLogin(ip, codigo);
        switch (r.situacao()) {
            case ACEITO -> {
                registrar("Login aceito de " + ip);
                ex.getResponseHeaders().add("Set-Cookie", ControleAcesso.NOME_COOKIE + "=" + r.token()
                        + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=" + acesso.segundosSessao());
                redirecionar(ex, "/");
            }
            case RECUSADO -> {
                registrar("Código errado de " + ip + " (restam " + r.tentativasRestantes() + ")");
                String aviso = r.tentativasRestantes() == 1 ? "Resta 1 tentativa."
                        : "Restam " + r.tentativasRestantes() + " tentativas.";
                enviarLogin(ex, 401, "Código incorreto. " + aviso);
            }
            case BLOQUEADO -> enviarLogin(ex, 429, "Muitas tentativas erradas. Tente de novo em "
                    + r.minutosBloqueio() + (r.minutosBloqueio() == 1 ? " minuto." : " minutos."));
        }
    }

    private void sair(HttpExchange ex) throws IOException {
        acesso.encerrarSessao(tokenDoCookie(ex));
        ex.getResponseHeaders().add("Set-Cookie", ControleAcesso.NOME_COOKIE
                + "=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
        redirecionar(ex, "/login");
    }

    private void apiDemandas(HttpExchange ex) throws IOException {
        if (!logado(ex)) {
            enviarJson(ex, 401, "{\"erro\":\"Sessão expirada.\"}");
            return;
        }

        String consulta = ex.getRequestURI().getRawQuery();
        String destinatario = null;
        if (consulta != null && !consulta.isEmpty()) {
            if (consulta.length() > TAMANHO_MAXIMO_CONSULTA) {
                enviarJson(ex, 400, "{\"erro\":\"Filtro inválido.\"}");
                return;
            }
            String valor = campoDoFormulario(consulta, "destinatario");
            if (valor != null && !valor.isEmpty() && !"TODOS".equals(valor)) {
                // Só aceita exatamente um dos nomes configurados em web.destinatarios.
                if (!cfg.destinatarios.contains(valor)) {
                    enviarJson(ex, 400, "{\"erro\":\"Filtro inválido.\"}");
                    return;
                }
                destinatario = valor;
            }
        }

        List<DemandaPedido> demandas;
        try {
            demandas = dao.listar(destinatario);
        } catch (SQLException e) {
            registrarErro("Erro ao consultar demandas", e);
            enviarJson(ex, 503, "{\"erro\":\"Não foi possível carregar as demandas agora.\"}");
            return;
        }

        StringBuilder sb = new StringBuilder(256 + demandas.size() * 200);
        sb.append("{\"atualizadoEm\":").append(Json.texto(LocalDateTime.now().withNano(0).toString()));
        sb.append(",\"destinatarios\":[");
        for (int i = 0; i < cfg.destinatarios.size(); i++) {
            sb.append(i > 0 ? "," : "").append(Json.texto(cfg.destinatarios.get(i)));
        }
        sb.append("],\"demandas\":[");
        for (int i = 0; i < demandas.size(); i++) {
            DemandaPedido d = demandas.get(i);
            sb.append(i > 0 ? "," : "").append('{');
            sb.append("\"destinatario\":").append(Json.texto(d.getDestinatario()));
            sb.append(",\"texto\":").append(Json.texto(d.getTexto()));
            sb.append(",\"cliente\":").append(Json.texto(d.getPedidoClienteNome()));
            sb.append(",\"entrega\":").append(Json.texto(
                    d.getPedidoDataEntrega() != null ? d.getPedidoDataEntrega().toString() : null));
            sb.append(",\"criadaEm\":").append(Json.texto(
                    d.getCriadoEm() != null ? d.getCriadoEm().withNano(0).toString() : null));
            sb.append('}');
        }
        sb.append("]}");
        enviarJson(ex, 200, sb.toString());
    }

    // ------------------------------------------------------------------
    // Sessão, origem e formulário
    // ------------------------------------------------------------------

    private boolean logado(HttpExchange ex) {
        return acesso.sessaoValida(tokenDoCookie(ex));
    }

    private static String tokenDoCookie(HttpExchange ex) {
        List<String> cabecalhos = ex.getRequestHeaders().get("Cookie");
        if (cabecalhos == null) {
            return null;
        }
        for (String cabecalho : cabecalhos) {
            for (String parte : cabecalho.split(";")) {
                String p = parte.trim();
                if (p.startsWith(ControleAcesso.NOME_COOKIE + "=")) {
                    return p.substring(ControleAcesso.NOME_COOKIE.length() + 1);
                }
            }
        }
        return null;
    }

    /**
     * Recusa POST vindo de outro site (proteção extra contra CSRF, além do
     * SameSite=Strict). Navegadores atuais mandam Origin em todo POST.
     */
    private static boolean mesmaOrigem(HttpExchange ex) {
        Headers h = ex.getRequestHeaders();
        String site = h.getFirst("Sec-Fetch-Site");
        if (site != null && !site.equals("same-origin") && !site.equals("none")) {
            return false;
        }
        String origem = h.getFirst("Origin");
        if (origem == null) {
            return true;
        }
        String host = h.getFirst("Host");
        return host != null && origem.equals("http://" + host);
    }

    /** Lê o corpo até o limite; devolve null se passar do limite. */
    private static byte[] lerCorpo(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            byte[] dados = in.readNBytes(TAMANHO_MAXIMO_FORMULARIO + 1);
            return dados.length > TAMANHO_MAXIMO_FORMULARIO ? null : dados;
        }
    }

    /** Valor do campo em "a=1&b=2" (formato de formulário/URL), ou null. */
    private static String campoDoFormulario(String dados, String nome) {
        for (String par : dados.split("&")) {
            int igual = par.indexOf('=');
            String chave = igual >= 0 ? par.substring(0, igual) : par;
            if (chave.equals(nome)) {
                try {
                    return URLDecoder.decode(igual >= 0 ? par.substring(igual + 1) : "", StandardCharsets.UTF_8);
                } catch (IllegalArgumentException e) {
                    return "";
                }
            }
        }
        return null;
    }

    private static String ip(HttpExchange ex) {
        return ex.getRemoteAddress().getAddress().getHostAddress();
    }

    // ------------------------------------------------------------------
    // Respostas
    // ------------------------------------------------------------------

    private static void cabecalhosDeSeguranca(Headers h) {
        h.set("Content-Security-Policy", CSP);
        h.set("X-Content-Type-Options", "nosniff");
        h.set("X-Frame-Options", "DENY");
        h.set("Referrer-Policy", "no-referrer");
        h.set("Cache-Control", "no-store");
        h.set("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        h.set("Cross-Origin-Opener-Policy", "same-origin");
        h.set("Cross-Origin-Resource-Policy", "same-origin");
    }

    private void enviarLogin(HttpExchange ex, int status, String mensagem) throws IOException {
        // As mensagens são fixas (montadas aqui, nunca vindas do navegador ou do banco),
        // mas passam pelo escape de HTML mesmo assim.
        String bloco = mensagem.isEmpty() ? ""
                : "<p class=\"aviso\" role=\"alert\">" + escaparHtml(mensagem) + "</p>";
        String html = modeloLogin.replace("<!--MENSAGEM-->", bloco);
        enviar(ex, status, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8));
    }

    private static void metodoNaoPermitido(HttpExchange ex, String permitidos) throws IOException {
        ex.getResponseHeaders().set("Allow", permitidos);
        enviarTexto(ex, 405, "Método não permitido.");
    }

    private static void redirecionar(HttpExchange ex, String destino) throws IOException {
        ex.getResponseHeaders().set("Location", destino);
        ex.sendResponseHeaders(303, -1);
    }

    private static void enviarJson(HttpExchange ex, int status, String json) throws IOException {
        enviar(ex, status, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void enviarTexto(HttpExchange ex, int status, String texto) throws IOException {
        enviar(ex, status, "text/plain; charset=utf-8", texto.getBytes(StandardCharsets.UTF_8));
    }

    private static void enviar(HttpExchange ex, int status, String tipo, byte[] corpo) throws IOException {
        ex.getResponseHeaders().set("Content-Type", tipo);
        ex.sendResponseHeaders(status, corpo.length == 0 ? -1 : corpo.length);
        if (corpo.length > 0) {
            try (OutputStream out = ex.getResponseBody()) {
                out.write(corpo);
            }
        }
    }

    static String escaparHtml(String s) {
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (char c : s.toCharArray()) {
            switch (c) {
                case '&' -> sb.append("&amp;");
                case '<' -> sb.append("&lt;");
                case '>' -> sb.append("&gt;");
                case '"' -> sb.append("&quot;");
                case '\'' -> sb.append("&#39;");
                default -> sb.append(c);
            }
        }
        return sb.toString();
    }

    private static byte[] recurso(String nome) throws IOException {
        try (InputStream in = ServidorWeb.class.getResourceAsStream("/web/" + nome)) {
            if (in == null) {
                throw new IOException("Arquivo da página não encontrado no .jar: web/" + nome);
            }
            return in.readAllBytes();
        }
    }

    // ------------------------------------------------------------------
    // Registro no console do servidor
    // ------------------------------------------------------------------

    static synchronized void registrar(String mensagem) {
        System.out.println("[" + LocalDateTime.now().format(FORMATO_LOG) + "] " + mensagem);
    }

    static synchronized void registrarErro(String mensagem, Throwable erro) {
        System.out.println("[" + LocalDateTime.now().format(FORMATO_LOG) + "] " + mensagem);
        erro.printStackTrace(System.out);
    }
}

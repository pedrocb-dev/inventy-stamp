package com.inventystamp.web;

import com.inventystamp.util.Configuracao;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Configurações do servidor web de demandas, lidas do config.properties
 * (chaves web.*; veja config.exemplo.properties).
 *
 * Nada de endereço, porta, usuário ou senha fica no código: se uma chave
 * obrigatória faltar, o servidor não inicia.
 */
final class ConfiguracaoWeb {

    static final int TAMANHO_MINIMO_CODIGO = 8;
    /** O mesmo valor de config.exemplo.properties: recusado para obrigar a troca. */
    private static final String CODIGO_DE_EXEMPLO = "troque-este-codigo";
    private static final Pattern NOME_DESTINATARIO = Pattern.compile("[A-Z0-9_]{1,40}");

    final String endereco;
    final int porta;
    /** SHA-256 do código de acesso (o código em si não é guardado aqui). */
    final byte[] hashCodigo;
    final List<String> destinatarios;
    final Duration duracaoSessao;
    final int maxTentativas;
    final Duration tempoBloqueio;

    private ConfiguracaoWeb(String endereco, int porta, byte[] hashCodigo, List<String> destinatarios,
                            Duration duracaoSessao, int maxTentativas, Duration tempoBloqueio) {
        this.endereco = endereco;
        this.porta = porta;
        this.hashCodigo = hashCodigo;
        this.destinatarios = destinatarios;
        this.duracaoSessao = duracaoSessao;
        this.maxTentativas = maxTentativas;
        this.tempoBloqueio = tempoBloqueio;
    }

    /** @throws IllegalStateException com uma mensagem para o console, se algo estiver errado */
    static ConfiguracaoWeb carregar() {
        if (!Configuracao.arquivoEncontrado()) {
            throw new IllegalStateException("config.properties não encontrado.");
        }

        String endereco = obrigatoria("web.endereco");
        int porta = inteiro("web.porta", null, 1, 65535);

        String codigo = obrigatoria("web.codigo.acesso");
        if (codigo.length() < TAMANHO_MINIMO_CODIGO) {
            throw new IllegalStateException("web.codigo.acesso precisa ter pelo menos "
                    + TAMANHO_MINIMO_CODIGO + " caracteres.");
        }
        if (codigo.equals(CODIGO_DE_EXEMPLO)) {
            throw new IllegalStateException("web.codigo.acesso ainda é o código de exemplo; troque-o.");
        }

        List<String> destinatarios = new ArrayList<>();
        for (String parte : obrigatoria("web.destinatarios").split(",")) {
            String nome = parte.trim().toUpperCase(Locale.ROOT);
            if (nome.isEmpty()) {
                continue;
            }
            if (!NOME_DESTINATARIO.matcher(nome).matches()) {
                throw new IllegalStateException("web.destinatarios: use só letras sem acento, "
                        + "números e _, separados por vírgula.");
            }
            if (!destinatarios.contains(nome)) {
                destinatarios.add(nome);
            }
        }
        if (destinatarios.isEmpty()) {
            throw new IllegalStateException("web.destinatarios está vazio.");
        }

        obrigatoria("web.db.url");
        String usuarioWeb = obrigatoria("web.db.usuario");
        obrigatoria("web.db.senha");
        String usuarioDesktop = Configuracao.get("db.usuario");
        if (usuarioWeb.equalsIgnoreCase("root")
                || (usuarioDesktop != null && usuarioWeb.equalsIgnoreCase(usuarioDesktop))) {
            throw new IllegalStateException("web.db.usuario deve ser o usuário MySQL somente leitura "
                    + "da página web, e não o root nem o usuário do app desktop.");
        }

        Duration sessao = Duration.ofHours(inteiro("web.sessao.horas", 12, 1, 24 * 30));
        int tentativas = inteiro("web.login.max.tentativas", 5, 1, 20);
        Duration bloqueio = Duration.ofMinutes(inteiro("web.login.bloqueio.minutos", 15, 1, 24 * 60));

        return new ConfiguracaoWeb(endereco, porta, sha256(codigo),
                Collections.unmodifiableList(destinatarios), sessao, tentativas, bloqueio);
    }

    static byte[] sha256(String texto) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    private static String obrigatoria(String chave) {
        String valor = Configuracao.get(chave);
        if (valor == null) {
            throw new IllegalStateException("Falta a chave " + chave + " no config.properties.");
        }
        return valor;
    }

    private static int inteiro(String chave, Integer padrao, int minimo, int maximo) {
        String valor = padrao == null ? obrigatoria(chave) : Configuracao.get(chave);
        if (valor == null) {
            return padrao;
        }
        try {
            int numero = Integer.parseInt(valor);
            if (numero < minimo || numero > maximo) {
                throw new NumberFormatException();
            }
            return numero;
        } catch (NumberFormatException e) {
            throw new IllegalStateException(chave + " deve ser um número entre " + minimo + " e " + maximo + ".");
        }
    }
}

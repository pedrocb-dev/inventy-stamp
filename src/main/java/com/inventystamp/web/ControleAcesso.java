package com.inventystamp.web;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Código de acesso, sessões e bloqueio por tentativas erradas.
 *
 * - O código digitado é comparado em tempo constante (MessageDigest.isEqual
 *   sobre o SHA-256, que também esconde o tamanho do código).
 * - Cada login certo cria uma sessão com token aleatório de 256 bits e
 *   expiração absoluta. As sessões ficam só na memória: reiniciar o servidor
 *   desconecta todos.
 * - Depois de N erros seguidos, o aparelho (IP) fica bloqueado por um tempo.
 *   Se a soma de erros de todos os aparelhos passar de 4×N dentro do tempo de
 *   bloqueio, o login fica bloqueado para todos (quem já entrou continua vendo).
 *
 * Todos os métodos são synchronized: o tráfego é pequeno e assim não há
 * condição de corrida na contagem de tentativas.
 */
final class ControleAcesso {

    static final String NOME_COOKIE = "inventy_sessao";

    private static final int MAX_SESSOES = 100;
    private static final int MAX_IPS_ACOMPANHADOS = 1000;
    private static final Pattern FORMATO_TOKEN = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final SecureRandom ALEATORIO = new SecureRandom();

    enum Situacao { ACEITO, RECUSADO, BLOQUEADO }

    record Resultado(Situacao situacao, String token, int tentativasRestantes, long minutosBloqueio) {
    }

    private static final class Falhas {
        int quantidade;
        Instant inicio;
        Instant bloqueadoAte;
    }

    private final byte[] hashCodigo;
    private final Duration duracaoSessao;
    private final int maxTentativas;
    private final Duration tempoBloqueio;

    private final Map<String, Instant> sessoes = new HashMap<>();
    private final Map<String, Falhas> falhasPorIp = new HashMap<>();
    private final Deque<Instant> falhasGerais = new ArrayDeque<>();
    private Instant bloqueioGeralAte = Instant.MIN;

    ControleAcesso(ConfiguracaoWeb cfg) {
        this.hashCodigo = cfg.hashCodigo;
        this.duracaoSessao = cfg.duracaoSessao;
        this.maxTentativas = cfg.maxTentativas;
        this.tempoBloqueio = cfg.tempoBloqueio;
    }

    synchronized Resultado tentarLogin(String ip, String codigoDigitado) {
        Instant agora = Instant.now();

        Instant bloqueio = bloqueioAte(ip, agora);
        if (bloqueio != null) {
            return new Resultado(Situacao.BLOQUEADO, null, 0, minutosAte(agora, bloqueio));
        }

        String digitado = codigoDigitado == null ? "" : codigoDigitado;
        boolean certo = MessageDigest.isEqual(ConfiguracaoWeb.sha256(digitado), hashCodigo);
        if (certo) {
            falhasPorIp.remove(ip);
            return new Resultado(Situacao.ACEITO, criarSessao(agora), 0, 0);
        }

        // Erro: conta por aparelho e no total.
        Falhas f = falhasPorIp.computeIfAbsent(ip, k -> new Falhas());
        if (f.inicio == null || f.inicio.plus(tempoBloqueio).isBefore(agora)) {
            f.quantidade = 0;
            f.inicio = agora;
        }
        f.quantidade++;

        falhasGerais.addLast(agora);
        limparFalhasGerais(agora);
        if (falhasGerais.size() >= maxTentativas * 4) {
            bloqueioGeralAte = agora.plus(tempoBloqueio);
            falhasGerais.clear();
            ServidorWeb.registrar("ALERTA: muitas tentativas erradas na rede; login bloqueado para todos por "
                    + tempoBloqueio.toMinutes() + " min.");
        }

        if (f.quantidade >= maxTentativas) {
            f.bloqueadoAte = agora.plus(tempoBloqueio);
            f.quantidade = 0;
            f.inicio = null;
            ServidorWeb.registrar("Login bloqueado para " + ip + " por " + tempoBloqueio.toMinutes() + " min.");
            return new Resultado(Situacao.BLOQUEADO, null, 0, tempoBloqueio.toMinutes());
        }
        if (bloqueioGeralAte.isAfter(agora)) {
            return new Resultado(Situacao.BLOQUEADO, null, 0, minutosAte(agora, bloqueioGeralAte));
        }
        limitarIpsAcompanhados(agora);
        return new Resultado(Situacao.RECUSADO, null, maxTentativas - f.quantidade, 0);
    }

    synchronized boolean sessaoValida(String token) {
        if (token == null || !FORMATO_TOKEN.matcher(token).matches()) {
            return false;
        }
        Instant expira = sessoes.get(token);
        if (expira == null) {
            return false;
        }
        if (expira.isBefore(Instant.now())) {
            sessoes.remove(token);
            return false;
        }
        return true;
    }

    synchronized void encerrarSessao(String token) {
        if (token != null) {
            sessoes.remove(token);
        }
    }

    long segundosSessao() {
        return duracaoSessao.toSeconds();
    }

    private String criarSessao(Instant agora) {
        if (sessoes.size() >= MAX_SESSOES) {
            sessoes.values().removeIf(expira -> expira.isBefore(agora));
        }
        if (sessoes.size() >= MAX_SESSOES) {
            // Remove a sessão que vence primeiro.
            String maisAntiga = null;
            Instant menor = Instant.MAX;
            for (Map.Entry<String, Instant> e : sessoes.entrySet()) {
                if (e.getValue().isBefore(menor)) {
                    menor = e.getValue();
                    maisAntiga = e.getKey();
                }
            }
            sessoes.remove(maisAntiga);
        }
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessoes.put(token, agora.plus(duracaoSessao));
        return token;
    }

    /** Fim do bloqueio que vale para este IP agora, ou null se não houver. */
    private Instant bloqueioAte(String ip, Instant agora) {
        Instant fim = null;
        if (bloqueioGeralAte.isAfter(agora)) {
            fim = bloqueioGeralAte;
        }
        Falhas f = falhasPorIp.get(ip);
        if (f != null && f.bloqueadoAte != null) {
            if (f.bloqueadoAte.isAfter(agora)) {
                if (fim == null || f.bloqueadoAte.isAfter(fim)) {
                    fim = f.bloqueadoAte;
                }
            } else {
                f.bloqueadoAte = null;
            }
        }
        return fim;
    }

    private void limparFalhasGerais(Instant agora) {
        Instant limite = agora.minus(tempoBloqueio);
        while (!falhasGerais.isEmpty() && falhasGerais.peekFirst().isBefore(limite)) {
            falhasGerais.removeFirst();
        }
    }

    /** Evita que a tabela de IPs cresça sem limite. */
    private void limitarIpsAcompanhados(Instant agora) {
        if (falhasPorIp.size() <= MAX_IPS_ACOMPANHADOS) {
            return;
        }
        Iterator<Falhas> it = falhasPorIp.values().iterator();
        while (it.hasNext()) {
            Falhas f = it.next();
            boolean bloqueado = f.bloqueadoAte != null && f.bloqueadoAte.isAfter(agora);
            boolean recente = f.inicio != null && f.inicio.plus(tempoBloqueio).isAfter(agora);
            if (!bloqueado && !recente) {
                it.remove();
            }
        }
        if (falhasPorIp.size() > MAX_IPS_ACOMPANHADOS) {
            bloqueioGeralAte = agora.plus(tempoBloqueio);
            ServidorWeb.registrar("ALERTA: tentativas de muitos endereços diferentes; login bloqueado para todos.");
        }
    }

    private static long minutosAte(Instant agora, Instant fim) {
        long segundos = Duration.between(agora, fim).getSeconds();
        return Math.max(1, (segundos + 59) / 60);
    }
}

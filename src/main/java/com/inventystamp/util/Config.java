package com.inventystamp.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Lê o config.properties do aplicativo.
 *
 * Ordem de busca:
 *  1. caminho passado em -Dinventy.config=/caminho/config.properties
 *  2. config.properties na pasta em que o aplicativo foi iniciado
 *  3. config.properties na pasta do inventy-stamp.jar
 */
public final class Config {

    private static Properties props;
    private static Path arquivoCarregado;

    private Config() {}

    public static synchronized Properties get() {
        if (props == null) carregar();
        return props;
    }

    public static String valor(String chave) {
        String v = get().getProperty(chave);
        return v == null ? null : v.trim();
    }

    public static String valor(String chave, String padrao) {
        String v = valor(chave);
        return v == null || v.isEmpty() ? padrao : v;
    }

    public static int inteiro(String chave, int padrao) {
        try {
            return Integer.parseInt(valor(chave, String.valueOf(padrao)));
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    /** Arquivo de onde a configuração foi lida, ou null se nenhum foi encontrado. */
    public static Path arquivoCarregado() {
        get();
        return arquivoCarregado;
    }

    private static void carregar() {
        props = new Properties();
        for (Path candidato : candidatos()) {
            if (Files.isRegularFile(candidato)) {
                try (InputStream in = Files.newInputStream(candidato);
                     InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                    props.load(reader);
                    arquivoCarregado = candidato.toAbsolutePath();
                    System.out.println("Configuração carregada de " + arquivoCarregado);
                    return;
                } catch (IOException e) {
                    System.out.println("Não foi possível ler " + candidato + ": " + e.getMessage());
                }
            }
        }
        System.out.println("Nenhum config.properties encontrado. Procurado em: " + candidatos());
    }

    private static List<Path> candidatos() {
        List<Path> lista = new ArrayList<>();
        String explicito = System.getProperty("inventy.config");
        if (explicito != null && !explicito.isBlank()) lista.add(Paths.get(explicito));
        lista.add(Paths.get("config.properties"));
        try {
            Path jar = Paths.get(Config.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path pasta = Files.isDirectory(jar) ? jar : jar.getParent();
            if (pasta != null) lista.add(pasta.resolve("config.properties"));
        } catch (Exception ignored) {
        }
        return lista;
    }
}

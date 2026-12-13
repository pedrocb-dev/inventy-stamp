package com.inventystamp.util;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.regex.Pattern;

public final class Texto {

    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");

    private Texto() {}

    /** Minúsculas, sem acentos e sem espaços nas pontas: "Fábio " vira "fabio". Usado nas buscas. */
    public static String normalizar(String s) {
        if (s == null) return "";
        String semAcento = MARCAS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
        return semAcento.toLowerCase().trim();
    }

    /** Formata dígitos como (11) 99999-9999 enquanto o usuário digita. */
    public static String formatarTelefone(String texto) {
        String digitos = texto == null ? "" : texto.replaceAll("[^0-9]", "");
        if (digitos.length() > 11) digitos = digitos.substring(0, 11);

        StringBuilder formatado = new StringBuilder();
        if (!digitos.isEmpty()) formatado.append("(").append(digitos, 0, Math.min(2, digitos.length()));
        if (digitos.length() >= 3) formatado.append(") ").append(digitos, 2, Math.min(7, digitos.length()));
        if (digitos.length() >= 8) formatado.append("-").append(digitos, 7, digitos.length());
        return formatado.toString();
    }

    /** Aceita "65", "65.00" ou "65,00". Retorna null se vazio; lança NumberFormatException se inválido. */
    public static BigDecimal paraValor(String texto) {
        if (texto == null || texto.isBlank()) return null;
        return new BigDecimal(texto.trim().replace(",", "."));
    }
}

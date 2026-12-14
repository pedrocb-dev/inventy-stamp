package com.inventystamp.web;

/**
 * Montagem mínima de JSON, sem bibliotecas externas.
 *
 * Além do escape exigido pelo JSON, troca &lt; &gt; &amp; ' por \\uXXXX, para que
 * um texto vindo do banco nunca vire HTML, mesmo se a resposta for aberta
 * diretamente no navegador. (Na página, o texto é exibido com textContent,
 * que também não interpreta HTML: são duas camadas de proteção contra XSS.)
 */
final class Json {

    private Json() {
    }

    /** O texto entre aspas, escapado; null vira null. */
    static String texto(String valor) {
        if (valor == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(valor.length() + 16);
        sb.append('"');
        for (int i = 0; i < valor.length(); i++) {
            char c = valor.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20 || c == '<' || c == '>' || c == '&' || c == '\''
                            || c == ' ' || c == ' ') {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}

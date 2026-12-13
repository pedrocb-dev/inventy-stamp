package com.inventystamp.util;

/** Diferenças entre Windows e Linux (abrir links, WhatsApp). */
public final class Sistema {

    private static final String OS = System.getProperty("os.name", "").toLowerCase();

    private Sistema() {}

    public static boolean isWindows() {
        return OS.contains("win");
    }

    public static boolean isMac() {
        return OS.contains("mac");
    }

    /**
     * Abre a conversa com o número no WhatsApp. No Windows usa o aplicativo instalado
     * (whatsapp://); no Linux, que não tem aplicativo oficial, abre o WhatsApp Web no navegador.
     */
    public static void abrirWhatsApp(String telefone) throws Exception {
        String numeros = telefone.replaceAll("[^0-9]", "");
        String numeroComDDI = numeros.startsWith("55") ? numeros : "55" + numeros;
        if (isWindows()) {
            abrirUrl("whatsapp://send?phone=" + numeroComDDI);
        } else {
            abrirUrl("https://web.whatsapp.com/send?phone=" + numeroComDDI);
        }
    }

    public static void abrirUrl(String url) throws Exception {
        String[] comando;
        if (isWindows()) comando = new String[]{"cmd", "/c", "start", url};
        else if (isMac()) comando = new String[]{"open", url};
        else comando = new String[]{"xdg-open", url};
        new ProcessBuilder(comando).start();
    }
}

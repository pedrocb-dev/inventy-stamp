package com.inventystamp.util;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Abre a conversa com um cliente no WhatsApp, de acordo com o sistema operacional.
 *
 *  - Windows: abre o aplicativo WhatsApp Desktop pelo link "whatsapp://".
 *  - Linux: não existe WhatsApp Desktop oficial. Se houver um aplicativo
 *    registrado para links "whatsapp://" (ex.: ZapZap), ele é usado; senão,
 *    a conversa é aberta no WhatsApp Web, no navegador padrão.
 *  - macOS: abre o aplicativo WhatsApp pelo link "whatsapp://".
 */
public final class WhatsApp {

    private static final String SO = System.getProperty("os.name", "").toLowerCase();

    private WhatsApp() {
    }

    /**
     * Abre a conversa com o telefone informado.
     *
     * @return false se o telefone estiver vazio ou se não foi possível abrir.
     */
    public static boolean abrirConversa(String telefone) {
        if (telefone == null) {
            return false;
        }
        String numeros = telefone.replaceAll("[^0-9]", "");
        if (numeros.isEmpty()) {
            return false;
        }
        String numeroComDDI = numeros.startsWith("55") ? numeros : "55" + numeros;
        String linkApp = "whatsapp://send?phone=" + numeroComDDI;
        String linkWeb = "https://web.whatsapp.com/send?phone=" + numeroComDDI;

        try {
            if (SO.contains("win")) {
                new ProcessBuilder("cmd", "/c", "start", linkApp).start();
            } else if (SO.contains("mac")) {
                new ProcessBuilder("open", linkApp).start();
            } else {
                String link = linuxTemAppWhatsApp() ? linkApp : linkWeb;
                new ProcessBuilder("xdg-open", link).start();
            }
            return true;
        } catch (IOException e) {
            System.out.println("Não foi possível abrir o WhatsApp: " + e.getMessage());
            return false;
        }
    }

    /** Verifica se algum aplicativo do Linux está registrado para abrir links "whatsapp://". */
    private static boolean linuxTemAppWhatsApp() {
        try {
            Process p = new ProcessBuilder("xdg-mime", "query", "default", "x-scheme-handler/whatsapp")
                    .redirectErrorStream(true)
                    .start();
            String saida = new String(p.getInputStream().readAllBytes()).trim();
            p.waitFor(2, TimeUnit.SECONDS);
            return !saida.isEmpty();
        } catch (Exception e) {
            return false;
        }
    }
}

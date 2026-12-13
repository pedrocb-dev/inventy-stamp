package com.inventystamp;

/**
 * Ponto de entrada do inventy-stamp.jar. Precisa ser uma classe que NÃO estende Application:
 * assim o "java -jar" consegue iniciar o JavaFX que vai dentro do jar, sem exigir o JavaFX SDK
 * instalado na máquina.
 */
public class Launcher {
    public static void main(String[] args) {
        MainApp.main(args);
    }
}

package jogo;

import jogo.engine.Janela;
import jogo.mundo.Jogo;

import static org.lwjgl.glfw.GLFW.glfwGetTime;

public class Main {
    public static void main(String[] args) {
        String captura = null;
        int quadrosCaptura = 180;
        String mapa = Config.MAPA;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--captura" -> captura = args[++i];
                case "--quadros" -> quadrosCaptura = Integer.parseInt(args[++i]);
                case "--mapa" -> mapa = args[++i];
                default -> System.out.println("Argumento ignorado: " + args[i]);
            }
        }

        imprimirControles();
        Janela janela = new Janela(Config.LARGURA, Config.ALTURA, Config.TITULO, Config.VSYNC, Config.MSAA);
        Jogo jogo = new Jogo(janela, mapa);

        double anterior = glfwGetTime();
        int quadro = 0;
        while (!janela.deveFechar()) {
            double agora = glfwGetTime();
            float dt = (float) Math.min(agora - anterior, 0.05); // limita travadas (ex.: ao arrastar a janela)
            anterior = agora;

            jogo.atualizar(dt);
            jogo.desenhar();

            quadro++;
            if (captura != null && quadro == quadrosCaptura) {
                jogo.capturar(captura);
            }
            jogo.salvarCapturaPendente();
            if (captura != null && quadro >= quadrosCaptura) janela.fechar();

            janela.trocarBuffers();
        }
        janela.destruir();
    }

    private static void imprimirControles() {
        System.out.println("""
                ==================== JogoCG ====================
                 W/A/S/D        anda (Shift corre)
                 Mouse ou setas mira
                 Botão esq./J   atira
                 1-5 / roda     troca de arma
                 Espaço         pula (segure no ar: jetpack)
                 C              câmera: terceira / primeira pessoa
                 N              chama a próxima onda
                 P pausa | R reinicia | F12 captura | F9 posição | Esc sai
                ================================================""");
    }
}

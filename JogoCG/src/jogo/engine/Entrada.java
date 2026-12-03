package jogo.engine;

import static org.lwjgl.glfw.GLFW.*;

public class Entrada {
    private final long janela;
    private final boolean[] atual = new boolean[GLFW_KEY_LAST + 1];
    private final boolean[] anterior = new boolean[GLFW_KEY_LAST + 1];
    private final boolean[] botoes = new boolean[GLFW_MOUSE_BUTTON_LAST + 1];
    private final double[] cx = new double[1], cy = new double[1];
    private double mouseX, mouseY;
    private float dx, dy;
    private boolean primeiraLeitura = true, mousePreso = false;
    private int quadrosIgnorar = 0;

    private float rolagemAcumulada, rolagem;

    public Entrada(Janela j) {
        this.janela = j.id;
        glfwSetScrollCallback(janela, (w, x, y) -> rolagemAcumulada += (float) y);
    }

    /** Chamar uma vez por quadro, antes da lógica. */
    public void atualizar() {
        for (int k = GLFW_KEY_SPACE; k <= GLFW_KEY_LAST; k++) {
            anterior[k] = atual[k];
            atual[k] = glfwGetKey(janela, k) == GLFW_PRESS;
        }
        rolagem = rolagemAcumulada;
        rolagemAcumulada = 0;
        for (int b = 0; b < botoes.length; b++) botoes[b] = glfwGetMouseButton(janela, b) == GLFW_PRESS;

        glfwGetCursorPos(janela, cx, cy);
        if (primeiraLeitura || !mousePreso || quadrosIgnorar > 0) {
            // logo depois de prender o cursor o GLFW "teleporta" o mouse: ignora esses saltos
            dx = dy = 0;
            primeiraLeitura = false;
            if (quadrosIgnorar > 0) quadrosIgnorar--;
        } else {
            dx = (float) (cx[0] - mouseX);
            dy = (float) (cy[0] - mouseY);
            if (Math.abs(dx) > 300 || Math.abs(dy) > 300) dx = dy = 0;
        }
        mouseX = cx[0];
        mouseY = cy[0];
    }

    /** Esconde o cursor e usa movimento relativo (mira com o mouse); false devolve o cursor. */
    public void prenderMouse(boolean prender) {
        mousePreso = prender;
        glfwSetInputMode(janela, GLFW_CURSOR, prender ? GLFW_CURSOR_DISABLED : GLFW_CURSOR_NORMAL);
        if (glfwRawMouseMotionSupported()) glfwSetInputMode(janela, GLFW_RAW_MOUSE_MOTION, prender ? GLFW_TRUE : GLFW_FALSE);
        primeiraLeitura = true;
        quadrosIgnorar = 5;
    }

    public boolean segurando(int tecla) { return atual[tecla]; }

    public boolean apertou(int tecla) { return atual[tecla] && !anterior[tecla]; }

    public boolean botao(int b) { return botoes[b]; }

    /** Cliques da roda do mouse neste quadro (+ para cima, - para baixo). */
    public float rolagem() { return rolagem; }

    public float mouseDx() { return dx; }

    public float mouseDy() { return dy; }

    /** -1, 0 ou +1 conforme as duas teclas. */
    public float eixo(int negativa, int positiva) {
        return (segurando(positiva) ? 1 : 0) - (segurando(negativa) ? 1 : 0);
    }
}

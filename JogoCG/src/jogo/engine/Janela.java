package jogo.engine;

import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;

import static org.lwjgl.glfw.Callbacks.glfwFreeCallbacks;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.system.MemoryUtil.NULL;

/** No Wayland usa XWayland (X11) por padrão, mais estável com NVIDIA; JOGO_WAYLAND=1 força Wayland nativo. */
public class Janela {
    public final long id;
    private int largura, altura;
    private boolean redimensionou = true;

    public Janela(int largura, int altura, String titulo, boolean vsync, int msaa) {
        this.largura = largura;
        this.altura = altura;
        GLFWErrorCallback.createPrint(System.err).set();

        boolean querWayland = "1".equals(System.getenv("JOGO_WAYLAND"));
        if (!querWayland && glfwPlatformSupported(GLFW_PLATFORM_X11)) {
            glfwInitHint(GLFW_PLATFORM, GLFW_PLATFORM_X11);
        }
        if (!glfwInit()) throw new IllegalStateException("Não foi possível iniciar o GLFW");

        glfwDefaultWindowHints();
        glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
        glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
        glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
        glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
        glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
        glfwWindowHint(GLFW_SAMPLES, msaa);

        id = glfwCreateWindow(largura, altura, titulo, NULL, NULL);
        if (id == NULL) throw new RuntimeException("Falha ao criar a janela GLFW");

        GLFWVidMode modo = glfwGetVideoMode(glfwGetPrimaryMonitor());
        if (modo != null) {
            glfwSetWindowPos(id, (modo.width() - largura) / 2, (modo.height() - altura) / 2);
        }
        glfwSetFramebufferSizeCallback(id, (w, lw, lh) -> {
            this.largura = lw;
            this.altura = lh;
            redimensionou = true;
        });

        glfwMakeContextCurrent(id);
        glfwSwapInterval(vsync ? 1 : 0);
        GL.createCapabilities();

        int[] w = new int[1], h = new int[1];
        glfwGetFramebufferSize(id, w, h);
        this.largura = w[0];
        this.altura = h[0];

        System.out.println("OpenGL " + glGetString(GL_VERSION) + " | " + glGetString(GL_RENDERER)
                + " | plataforma GLFW: " + switch (glfwGetPlatform()) {
                    case GLFW_PLATFORM_WAYLAND -> "Wayland";
                    case GLFW_PLATFORM_X11 -> "X11";
                    case GLFW_PLATFORM_WIN32 -> "Windows";
                    case GLFW_PLATFORM_COCOA -> "macOS";
                    default -> "outra";
                });
        glfwShowWindow(id);
    }

    public boolean deveFechar() { return glfwWindowShouldClose(id); }
    public void fechar() { glfwSetWindowShouldClose(id, true); }
    public void setTitulo(String t) { glfwSetWindowTitle(id, t); }
    public int largura() { return largura; }
    public int altura() { return altura; }
    public float aspecto() { return altura == 0 ? 1 : (float) largura / altura; }

    /** Retorna true uma vez após cada redimensionamento (para refazer viewport/projeção). */
    public boolean consumirRedimensionamento() {
        boolean r = redimensionou;
        redimensionou = false;
        return r;
    }

    public void trocarBuffers() {
        glfwSwapBuffers(id);
        glfwPollEvents();
    }

    public void destruir() {
        glfwFreeCallbacks(id);
        glfwDestroyWindow(id);
        glfwTerminate();
        GLFWErrorCallback cb = glfwSetErrorCallback(null);
        if (cb != null) cb.free();
    }
}

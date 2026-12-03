package jogo.engine;

import static org.lwjgl.opengl.GL11.*;

public class Hud {
    private final Shader sh = new Shader("hud.vert", "hud.frag");
    private final Malha quad = Malha.quad();
    private final Textura branca = Textura.cor(255, 255, 255);

    public void comecar(int largura, int altura) {
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        sh.usar();
        sh.set("uTela", (float) largura, (float) altura);
        sh.set("uTex", 0);
        sh.set("uUVRet", 0, 0, 1, 1);
    }

    public void terminar() {
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }

    public void retangulo(float x, float y, float w, float h, float r, float g, float b, float a) {
        imagem(branca, x, y, w, h, r, g, b, a);
    }

    public void moldura(float x, float y, float w, float h, float e, float r, float g, float b, float a) {
        retangulo(x, y, w, e, r, g, b, a);
        retangulo(x, y + h - e, w, e, r, g, b, a);
        retangulo(x, y + e, e, h - 2 * e, r, g, b, a);
        retangulo(x + w - e, y + e, e, h - 2 * e, r, g, b, a);
    }

    public void imagem(Textura t, float x, float y, float w, float h, float r, float g, float b, float a) {
        sh.set("uRet", x, y, w, h);
        sh.set("uCor", r, g, b, a);
        t.usar(0);
        quad.desenhar();
    }

    public void imagem(Textura t, float x, float y, float w, float h) {
        imagem(t, x, y, w, h, 1, 1, 1, 1);
    }

    /**
     * Escreve um número com as imagens dos dígitos (num_0..9 do Quake têm proporção 1:2).
     * Devolve a largura usada. alinharDireita: x é a borda direita.
     */
    public float numero(Textura[] digitos, int valor, float x, float y, float altura, boolean alinharDireita, float a) {
        String s = Integer.toString(Math.max(0, valor));
        float w = altura / 2;
        float total = w * s.length();
        float px = alinharDireita ? x - total : x;
        for (int i = 0; i < s.length(); i++) {
            imagem(digitos[s.charAt(i) - '0'], px + i * w, y, w, altura, 1, 1, 1, a);
        }
        return total;
    }

    /**
     * Escreve texto com a fonte do console do Quake 2 (conchars.png: 16 × 16 caracteres de 8 × 8 px,
     * na ordem ASCII). alinhamento: 0 = x é a esquerda, 0.5 = x é o centro, 1 = x é a direita.
     * Devolve a largura usada.
     */
    public float texto(Textura fonte, String s, float x, float y, float tamanho,
                       float alinhamento, float r, float g, float b, float a) {
        float total = tamanho * s.length();
        float px = x - total * alinhamento;
        for (int i = 0; i < s.length(); i++) {
            int c = s.charAt(i) & 0x7F;
            if (c == ' ') continue;
            // a textura é invertida ao carregar: a linha 0 da imagem fica em v = 1
            float u0 = (c % 16) / 16f, v1 = 1 - (c / 16) / 16f;
            sh.set("uUVRet", u0, v1 - 1 / 16f, u0 + 1 / 16f, v1);
            imagem(fonte, px + i * tamanho, y, tamanho, tamanho, r, g, b, a);
        }
        sh.set("uUVRet", 0, 0, 1, 1);
        return total;
    }

    public float textoSombra(Textura fonte, String s, float x, float y, float tamanho,
                             float alinhamento, float r, float g, float b, float a) {
        float d = Math.max(1, tamanho / 8);
        texto(fonte, s, x + d, y + d, tamanho, alinhamento, 0, 0, 0, a * 0.8f);
        return texto(fonte, s, x, y, tamanho, alinhamento, r, g, b, a);
    }
}

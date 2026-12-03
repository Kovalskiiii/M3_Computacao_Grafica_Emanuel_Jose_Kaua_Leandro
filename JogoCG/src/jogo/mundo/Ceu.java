package jogo.mundo;

import jogo.engine.Malha;
import jogo.engine.Shader;
import jogo.engine.Textura;

import static org.lwjgl.opengl.GL11.*;

/** Orientação das 6 imagens: tabelas skytexorder e st_to_vec do gl_warp.c do Quake 2. */
public class Ceu {
    private static final String[] SUFIXO = {"rt", "bk", "lf", "ft", "up", "dn"};
    private static final int[] ORDEM = {0, 2, 1, 3, 4, 5};
    private static final int[][] ST_PARA_VETOR = {
            {3, -1, 2}, {-3, 1, 2}, {1, 3, 2}, {-1, -3, 2}, {-2, -1, 3}, {2, -1, -3}};

    private final Shader sh = new Shader("ceu.vert", "ceu.frag");
    private final Malha[] faces = new Malha[6];
    private final Textura[] imagens = new Textura[6];

    public Ceu(String nome) {
        float[][] cantos = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 6; i++) {
            imagens[i] = new Textura("assets/ceu/" + nome + SUFIXO[ORDEM[i]] + ".png", false, Textura.Filtro.LINEAR);
            float[] v = new float[6 * Malha.FLOATS_POR_VERTICE];
            int k = 0;
            for (float[] c : cantos) {
                float[] b = {c[0] * 10, c[1] * 10, 10};
                float[] q = new float[3]; // vetor nos eixos do Quake
                for (int j = 0; j < 3; j++) {
                    int idx = ST_PARA_VETOR[i][j];
                    q[j] = idx < 0 ? -b[-idx - 1] : b[idx - 1];
                }
                v[k++] = -q[1]; v[k++] = q[2]; v[k++] = -q[0];  // Quake -> OpenGL
                v[k++] = 0; v[k++] = 0; v[k++] = 0;              // normal (não usada)
                // no Quake t = +1 é o topo da imagem; nossas texturas têm v = 1 no topo
                v[k++] = (c[0] + 1) / 2; v[k++] = (c[1] + 1) / 2;
            }
            faces[i] = new Malha(v);
        }
    }

    public void desenhar(Jogo jogo) {
        glDepthMask(false);
        glDisable(GL_DEPTH_TEST);
        jogo.prepararShader(sh);
        sh.set("uTex", 0);
        for (int i = 0; i < 6; i++) {
            imagens[i].usar(0);
            faces[i].desenhar();
        }
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
    }
}

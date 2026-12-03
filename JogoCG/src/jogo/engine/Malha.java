package jogo.engine;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;

public class Malha {
    public static final int FLOATS_POR_VERTICE = 8;

    private final int vao;
    private final int quantidade;
    private final boolean indexada;

    public Malha(float[] vertices, int[] indices) {
        vao = glGenVertexArrays();
        glBindVertexArray(vao);

        int vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, vertices, GL_STATIC_DRAW);

        int passo = FLOATS_POR_VERTICE * Float.BYTES;
        glVertexAttribPointer(0, 3, GL_FLOAT, false, passo, 0);
        glEnableVertexAttribArray(0);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, passo, 3L * Float.BYTES);
        glEnableVertexAttribArray(1);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, passo, 6L * Float.BYTES);
        glEnableVertexAttribArray(2);

        if (indices != null) {
            int ebo = glGenBuffers();
            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo);
            glBufferData(GL_ELEMENT_ARRAY_BUFFER, indices, GL_STATIC_DRAW);
            quantidade = indices.length;
            indexada = true;
        } else {
            quantidade = vertices.length / FLOATS_POR_VERTICE;
            indexada = false;
        }
        glBindVertexArray(0);
    }

    public Malha(float[] vertices) {
        this(vertices, null);
    }

    public void desenhar() {
        glBindVertexArray(vao);
        if (indexada) glDrawElements(GL_TRIANGLES, quantidade, GL_UNSIGNED_INT, 0);
        else glDrawArrays(GL_TRIANGLES, 0, quantidade);
    }

    /** Quadrado 1x1 no plano XY, centrado, normal +Z. */
    public static Malha quad() {
        return new Malha(new float[]{
                -0.5f, -0.5f, 0, 0, 0, 1, 0, 0,
                 0.5f, -0.5f, 0, 0, 0, 1, 1, 0,
                 0.5f,  0.5f, 0, 0, 0, 1, 1, 1,
                -0.5f, -0.5f, 0, 0, 0, 1, 0, 0,
                 0.5f,  0.5f, 0, 0, 0, 1, 1, 1,
                -0.5f,  0.5f, 0, 0, 0, 1, 0, 1,
        });
    }

    /** Grade plana NxN no plano XZ, centrada, de lado "tamanho" (usada na água). */
    public static Malha grade(int n, float tamanho) {
        float[] v = new float[(n + 1) * (n + 1) * FLOATS_POR_VERTICE];
        int i = 0;
        for (int z = 0; z <= n; z++) {
            for (int x = 0; x <= n; x++) {
                v[i++] = (x / (float) n - 0.5f) * tamanho;
                v[i++] = 0;
                v[i++] = (z / (float) n - 0.5f) * tamanho;
                v[i++] = 0; v[i++] = 1; v[i++] = 0;
                v[i++] = x / (float) n; v[i++] = z / (float) n;
            }
        }
        return new Malha(v, indicesGrade(n + 1));
    }

    /** Índices de uma grade de lado x lado vértices (2 triângulos por célula). */
    public static int[] indicesGrade(int lado) {
        int[] idx = new int[(lado - 1) * (lado - 1) * 6];
        int k = 0;
        for (int z = 0; z < lado - 1; z++) {
            for (int x = 0; x < lado - 1; x++) {
                int a = z * lado + x, b = a + 1, c = a + lado, d = c + 1;
                idx[k++] = a; idx[k++] = c; idx[k++] = b;
                idx[k++] = b; idx[k++] = c; idx[k++] = d;
            }
        }
        return idx;
    }
}

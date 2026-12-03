package jogo.engine;

import org.joml.Vector3f;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;

/** Eixos: Quake (x frente, y esquerda, z cima) -> OpenGL: (x, y, z) -> (-y, z, -x). */
public class ModeloMD2 {
    private static final int FLOATS_QUADRO = 6; // pos.xyz + normal.xyz por canto de triângulo

    public final int numQuadros;
    public final String[] nomes;
    public final Textura skin;
    private final int cantos;          // vértices desenhados (3 por triângulo)
    private final int vao, vboQuadros;
    private final float[][] posicoes;  // [quadro][vertice*3] em coordenadas GL, para "pontos de encaixe"

    public static ModeloMD2 carregarMd2(String arquivo, Textura skin) {
        ByteBuffer b;
        try {
            b = ByteBuffer.wrap(Files.readAllBytes(Path.of(arquivo))).order(ByteOrder.LITTLE_ENDIAN);
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui ler " + arquivo, e);
        }
        if (b.getInt(0) != 0x32504449) throw new IllegalStateException(arquivo + " não é MD2 (IDP2)");
        int skinW = b.getInt(8), skinH = b.getInt(12), tamQuadro = b.getInt(16);
        int nVert = b.getInt(24), nSt = b.getInt(28), nTri = b.getInt(32), nQuadros = b.getInt(40);
        int ofsSt = b.getInt(48), ofsTri = b.getInt(52), ofsQuadros = b.getInt(56);

        float[] st = new float[nSt * 2];
        for (int i = 0; i < nSt * 2; i++) st[i] = b.getShort(ofsSt + i * 2);

        int[] triV = new int[nTri * 3], triT = new int[nTri * 3];
        for (int t = 0; t < nTri; t++) {
            for (int k = 0; k < 3; k++) {
                triV[t * 3 + k] = b.getShort(ofsTri + t * 12 + k * 2) & 0xFFFF;
                triT[t * 3 + k] = b.getShort(ofsTri + t * 12 + 6 + k * 2) & 0xFFFF;
            }
        }

        float[][] quadros = new float[nQuadros][];
        String[] nomes = new String[nQuadros];
        byte[] nome = new byte[16];
        for (int f = 0; f < nQuadros; f++) {
            int o = ofsQuadros + f * tamQuadro;
            float[] escala = {b.getFloat(o), b.getFloat(o + 4), b.getFloat(o + 8)};
            float[] desloc = {b.getFloat(o + 12), b.getFloat(o + 16), b.getFloat(o + 20)};
            b.get(o + 24, nome);
            nomes[f] = new String(nome, StandardCharsets.US_ASCII).split("\0")[0];
            float[] q = new float[nVert * 3];
            for (int v = 0; v < nVert; v++) {
                int ov = o + 40 + v * 4;
                float[] p = new float[3];
                for (int k = 0; k < 3; k++) p[k] = (b.get(ov + k) & 0xFF) * escala[k] + desloc[k];
                quakeParaGL(p, q, v);
            }
            quadros[f] = q;
        }
        return new ModeloMD2(arquivo, nVert, quadros, nomes, triV, triT, st, skinW, skinH, skin);
    }

    private static void quakeParaGL(float[] p, float[] destino, int v) {
        destino[v * 3] = -p[1];
        destino[v * 3 + 1] = p[2];
        destino[v * 3 + 2] = -p[0];
    }

    private ModeloMD2(String arquivo, int nVert, float[][] quadros, String[] nomes, int[] triV, int[] triT,
                      float[] st, int skinW, int skinH, Textura skin) {
        this.numQuadros = quadros.length;
        this.nomes = nomes;
        this.skin = skin;
        this.posicoes = quadros;
        this.cantos = triV.length;

        // normais suaves por quadro (média das faces); a tabela de 162 normais do MD2 não é usada
        float sinal = sinalNormais(quadros[0], triV, nVert);
        float[] dados = new float[numQuadros * cantos * FLOATS_QUADRO];
        float[] nor = new float[nVert * 3];
        for (int f = 0; f < numQuadros; f++) {
            float[] q = quadros[f];
            normaisSuaves(q, triV, nor, sinal);
            int base = f * cantos * FLOATS_QUADRO;
            for (int c = 0; c < cantos; c++) {
                int v = triV[c], o = base + c * FLOATS_QUADRO;
                System.arraycopy(q, v * 3, dados, o, 3);
                System.arraycopy(nor, v * 3, dados, o + 3, 3);
            }
        }
        // UV é igual em todos os quadros: VBO separado. A textura é carregada invertida (v=0 embaixo).
        float[] uv = new float[cantos * 2];
        for (int c = 0; c < cantos; c++) {
            uv[c * 2] = st[triT[c] * 2] / skinW;
            uv[c * 2 + 1] = 1 - st[triT[c] * 2 + 1] / skinH;
        }

        vao = glGenVertexArrays();
        glBindVertexArray(vao);
        int vboUV = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vboUV);
        glBufferData(GL_ARRAY_BUFFER, uv, GL_STATIC_DRAW);
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 0, 0);
        glEnableVertexAttribArray(2);

        vboQuadros = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vboQuadros);
        glBufferData(GL_ARRAY_BUFFER, dados, GL_STATIC_DRAW);
        for (int a : new int[]{0, 1, 3, 4}) glEnableVertexAttribArray(a);
        apontarQuadros(0, 0);
        glBindVertexArray(0);

        System.out.printf("MD2 %s: %d vértices, %d triângulos, %d quadros%n", arquivo, nVert, cantos / 3, numQuadros);
    }

    /** +1 se a ordem dos triângulos gera normais para fora do modelo, -1 caso contrário. */
    private static float sinalNormais(float[] q, int[] triV, int nVert) {
        float[] nor = new float[nVert * 3];
        normaisSuaves(q, triV, nor, 1);
        float cx = 0, cy = 0, cz = 0;
        for (int v = 0; v < nVert; v++) { cx += q[v * 3]; cy += q[v * 3 + 1]; cz += q[v * 3 + 2]; }
        cx /= nVert; cy /= nVert; cz /= nVert;
        float soma = 0;
        for (int v = 0; v < nVert; v++) {
            soma += nor[v * 3] * (q[v * 3] - cx) + nor[v * 3 + 1] * (q[v * 3 + 1] - cy) + nor[v * 3 + 2] * (q[v * 3 + 2] - cz);
        }
        return soma >= 0 ? 1 : -1;
    }

    private static void normaisSuaves(float[] q, int[] triV, float[] nor, float sinal) {
        java.util.Arrays.fill(nor, 0);
        for (int t = 0; t < triV.length; t += 3) {
            int a = triV[t] * 3, b = triV[t + 1] * 3, c = triV[t + 2] * 3;
            float ux = q[b] - q[a], uy = q[b + 1] - q[a + 1], uz = q[b + 2] - q[a + 2];
            float vx = q[c] - q[a], vy = q[c + 1] - q[a + 1], vz = q[c + 2] - q[a + 2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            for (int i : new int[]{a, b, c}) { nor[i] += nx; nor[i + 1] += ny; nor[i + 2] += nz; }
        }
        for (int i = 0; i < nor.length; i += 3) {
            float l = (float) Math.sqrt(nor[i] * nor[i] + nor[i + 1] * nor[i + 1] + nor[i + 2] * nor[i + 2]);
            if (l > 0) { l = sinal / l; nor[i] *= l; nor[i + 1] *= l; nor[i + 2] *= l; }
            else nor[i + 1] = 1;
        }
    }

    private void apontarQuadros(int a, int b) {
        int passo = FLOATS_QUADRO * Float.BYTES;
        long oa = (long) a * cantos * passo, ob = (long) b * cantos * passo;
        glVertexAttribPointer(0, 3, GL_FLOAT, false, passo, oa);
        glVertexAttribPointer(1, 3, GL_FLOAT, false, passo, oa + 3L * Float.BYTES);
        glVertexAttribPointer(3, 3, GL_FLOAT, false, passo, ob);
        glVertexAttribPointer(4, 3, GL_FLOAT, false, passo, ob + 3L * Float.BYTES);
    }

    /** Desenha misturando os quadros a e b (o shader md2.vert precisa estar ativo, com uLerp definido). */
    public void desenhar(int a, int b) {
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vboQuadros);
        apontarQuadros(a, b);
        skin.usar(0);
        glDrawArrays(GL_TRIANGLES, 0, cantos);
    }

    /** Posição (coordenadas do modelo) de um vértice, interpolada entre os quadros a e b. */
    public Vector3f ponto(int vertice, int a, int b, float t, Vector3f destino) {
        float[] pa = posicoes[a], pb = posicoes[b];
        int i = vertice * 3;
        return destino.set(pa[i] + (pb[i] - pa[i]) * t, pa[i + 1] + (pb[i + 1] - pa[i + 1]) * t, pa[i + 2] + (pb[i + 2] - pa[i + 2]) * t);
    }

    /** Caixa envolvente {minX, minY, minZ, maxX, maxY, maxZ} de um quadro (coordenadas GL do modelo). */
    public float[] limites(int quadro) {
        float[] q = posicoes[quadro];
        float[] r = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i < q.length; i += 3) {
            for (int k = 0; k < 3; k++) {
                r[k] = Math.min(r[k], q[i + k]);
                r[3 + k] = Math.max(r[3 + k], q[i + k]);
            }
        }
        return r;
    }

    /** Vértice mais à frente (menor z) dentro da faixa x ∈ [xMin, xMax] com y >= yMin, no quadro dado. */
    public int verticeMaisAFrente(int quadro, float xMin, float xMax, float yMin) {
        float[] q = posicoes[quadro];
        int melhor = 0;
        float menorZ = Float.POSITIVE_INFINITY;
        for (int v = 0; v < q.length / 3; v++) {
            float x = q[v * 3], y = q[v * 3 + 1], z = q[v * 3 + 2];
            if (x >= xMin && x <= xMax && y >= yMin && z < menorZ) {
                menorZ = z;
                melhor = v;
            }
        }
        return melhor;
    }
}

package jogo.mundo;

import jogo.Config;
import jogo.engine.Malha;
import jogo.engine.Shader;
import jogo.engine.Textura;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Random;

/** .hgt: grade de int16 big-endian (metros), linha 0 = norte; -32768 = sem dado. */
public class Terreno implements Cenario {
    private final float[][] altura; // em unidades de mundo
    private final int n;            // vértices por lado
    private final float celula;
    private final float meio;       // metade do tamanho total
    public final Malha malha;
    /** 255 onde é mar (ligado à borda), 0 onde é terra: a água só é desenhada onde vale 255. */
    public final Textura mascaraMar;

    private final Shader shTerreno = new Shader("terreno.vert", "terreno.frag");
    private final Shader shAgua = new Shader("agua.vert", "agua.frag");
    private final Textura texAtlas = new Textura("assets/texturas/terreno_atlas.png", true);
    private final Malha malhaAgua;
    private final Matrix4f identidade = new Matrix4f();
    private final Vector3f inicio;

    public Terreno(String arquivo, int reducao, float celula, float escalaAltura) {
        this.celula = celula;
        ShortBuffer dados;
        int lado;
        try {
            byte[] bytes = Files.readAllBytes(Path.of(arquivo));
            lado = (int) Math.sqrt(bytes.length / 2.0);
            dados = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN).asShortBuffer();
        } catch (IOException e) {
            throw new UncheckedIOException("Não consegui ler o terreno " + arquivo, e);
        }

        // reduz a resolução pela média de blocos reducao x reducao
        n = lado / reducao;
        meio = (n - 1) * celula / 2f;
        float[][] metros = new float[n][n];
        boolean[][] baixo = new boolean[n][n]; // maioria das amostras <= 0 m (mar ou ruído)
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                float soma = 0;
                int baixas = 0;
                for (int y = 0; y < reducao; y++) {
                    for (int x = 0; x < reducao; x++) {
                        int h = dados.get((j * reducao + y) * lado + (i * reducao + x));
                        if (h <= 0) baixas++; // inclui -32768 (sem dado)
                        else soma += h;
                    }
                }
                metros[j][i] = soma / (reducao * reducao);
                baixo[j][i] = baixas * 2 >= reducao * reducao;
            }
        }

        // Só é mar o que estiver conectado à borda do mapa (flood fill / busca em largura).
        // Sem isso, o ruído do SRTM em planícies baixas vira "poças" no meio da terra.
        boolean[][] mar = new boolean[n][n];
        ArrayDeque<int[]> fila = new ArrayDeque<>();
        for (int k = 0; k < n; k++) {
            for (int[] c : new int[][]{{k, 0}, {k, n - 1}, {0, k}, {n - 1, k}}) {
                if (baixo[c[1]][c[0]] && !mar[c[1]][c[0]]) {
                    mar[c[1]][c[0]] = true;
                    fila.add(c);
                }
            }
        }
        int[][] vizinhos = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!fila.isEmpty()) {
            int[] c = fila.poll();
            for (int[] d : vizinhos) {
                int x = c[0] + d[0], y = c[1] + d[1];
                if (x >= 0 && y >= 0 && x < n && y < n && baixo[y][x] && !mar[y][x]) {
                    mar[y][x] = true;
                    fila.add(new int[]{x, y});
                }
            }
        }

        altura = new float[n][n];
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                float m = mar[j][i] ? -30 : Math.max(metros[j][i], 3); // fundo do mar abaixo da água
                altura[j][i] = m * escalaAltura;
            }
        }
        malha = criarMalha();
        byte[] m = new byte[n * n];
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) m[j * n + i] = (byte) (mar[j][i] ? 255 : 0);
        mascaraMar = Textura.mascara(m, n, n);
        malhaAgua = Malha.grade(256, tamanho() * 2.5f);
        inicio = procurarTerra(0, 0, 0, 600, 10, new Random(1));
        System.out.printf("Terreno %s: %dx%d amostras -> %dx%d vértices, %.0f x %.0f unidades%n",
                arquivo, lado, lado, n, n, tamanho(), tamanho());
    }

    private Malha criarMalha() {
        float[] v = new float[n * n * Malha.FLOATS_POR_VERTICE];
        int k = 0;
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                // normal por diferenças centrais: n = (h(i-1)-h(i+1), 2*celula, h(j-1)-h(j+1))
                float nx = h(i - 1, j) - h(i + 1, j);
                float nz = h(i, j - 1) - h(i, j + 1);
                float ny = 2 * celula;
                float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                v[k++] = -meio + i * celula;
                v[k++] = altura[j][i];
                v[k++] = -meio + j * celula;
                v[k++] = nx / len; v[k++] = ny / len; v[k++] = nz / len;
                v[k++] = i / (float) (n - 1); v[k++] = j / (float) (n - 1);
            }
        }
        return new Malha(v, Malha.indicesGrade(n));
    }

    private float h(int i, int j) {
        i = Math.max(0, Math.min(n - 1, i));
        j = Math.max(0, Math.min(n - 1, j));
        return altura[j][i];
    }

    /** Altura do chão em (x,z) com interpolação bilinear. Fora do mapa = fundo do mar. */
    public float alturaEm(float x, float z) {
        float gx = (x + meio) / celula, gz = (z + meio) / celula;
        if (gx < 0 || gz < 0 || gx >= n - 1 || gz >= n - 1) return -3f;
        int i = (int) gx, j = (int) gz;
        float fx = gx - i, fz = gz - j;
        float a = altura[j][i] * (1 - fx) + altura[j][i + 1] * fx;
        float b = altura[j + 1][i] * (1 - fx) + altura[j + 1][i + 1] * fx;
        return a * (1 - fz) + b * fz;
    }

    /** Maior altura numa região quadrada (para os inimigos voarem acima dos morros). */
    public float alturaMaxima(float x, float z, float raio) {
        float max = -Float.MAX_VALUE;
        for (float dz = -raio; dz <= raio; dz += celula * 2) {
            for (float dx = -raio; dx <= raio; dx += celula * 2) {
                max = Math.max(max, alturaEm(x + dx, z + dz));
            }
        }
        return max;
    }

    public boolean dentro(float x, float z, float margem) {
        return Math.abs(x) < meio - margem && Math.abs(z) < meio - margem;
    }

    public float tamanho() { return 2 * meio; }

    @Override public float chao(float x, float yTopo, float z) { return alturaEm(x, z); }

    @Override public boolean solido(float x, float y, float z) { return y < alturaEm(x, z); }

    @Override public float passo() { return 0.5f; }

    /** No terreno dá para subir qualquer morro; só a água funda e a borda do mapa bloqueiam. */
    @Override public boolean livre(float x, float pes, float z, float raio, float altura) {
        return dentro(x, z, 10) && alturaEm(x, z) > Config.AGUA_FUNDA;
    }

    @Override public boolean dentroDaArea(float x, float z) { return dentro(x, z, 30); }

    @Override public float limiteQueda() { return -100; }

    /** Spawn fixo: sempre o mesmo ponto de terra firme (sorteado com semente fixa) olhando para -Z. */
    @Override public Ponto inicioJogador(Random rnd) { return new Ponto(new Vector3f(inicio), 0); }

    @Override public Vector3f pontoInimigo(Vector3f jogador, Random rnd) {
        float a = rnd.nextFloat() * 6.283f;
        return procurarTerra(jogador.x + (float) Math.cos(a) * 70, jogador.z + (float) Math.sin(a) * 70, 0, 120, 3, rnd);
    }

    @Override public Vector3f pontoItem(Random rnd) {
        float a = rnd.nextFloat() * 6.283f, r = 20 + rnd.nextFloat() * 200;
        return procurarTerra(inicio.x + (float) Math.cos(a) * r, inicio.z + (float) Math.sin(a) * r, 0, 80, 1.5f, rnd);
    }

    @Override public float[] corCeu() { return Config.COR_CEU; }

    @Override public float[] neblina() { return new float[]{Config.NEBLINA_INICIO, Config.NEBLINA_FIM}; }

    @Override public void desenharCeu(Jogo jogo) { /* só a cor de fundo (glClearColor) */ }

    @Override public void desenharOpaco(Jogo jogo) {
        jogo.prepararShader(shTerreno);
        shTerreno.set("uModel", identidade);
        texAtlas.usar(0);
        malha.desenhar();
    }

    /** Água com ondas no vertex shader, desenhada só sobre o mar. */
    @Override public void desenharTransparente(Jogo jogo) {
        jogo.prepararShader(shAgua);
        shAgua.set("uModel", new Matrix4f().translation(0, Config.NIVEL_AGUA, 0));
        shAgua.set("uTempo", jogo.tempo());
        shAgua.set("uMascaraParam", meio, celula, n);
        shAgua.set("uMascara", 1);
        mascaraMar.usar(1);
        texAtlas.usar(0);
        malhaAgua.desenhar();
    }

    /** Ponto em terra firme (sem água num raio "folga") a distância entre rMin e rMax de (cx, cz). */
    private Vector3f procurarTerra(float cx, float cz, float rMin, float rMax, float folga, Random rnd) {
        for (float r = rMin; r <= rMax; r += 4) {
            int passos = Math.max(1, (int) (r / 3));
            float a0 = rnd.nextFloat() * 6.283f;
            for (int k = 0; k < passos; k++) {
                float a = a0 + k * 6.283f / passos;
                float x = cx + (float) Math.cos(a) * r, z = cz + (float) Math.sin(a) * r;
                if (terraFirme(x, z, folga)) return new Vector3f(x, alturaEm(x, z), z);
            }
        }
        return new Vector3f(cx, Math.max(alturaEm(cx, cz), Config.NIVEL_AGUA), cz);
    }

    private boolean terraFirme(float x, float z, float folga) {
        if (!dentro(x, z, 40)) return false;
        for (float dz = -folga; dz <= folga; dz += folga / 2) {
            for (float dx = -folga; dx <= folga; dx += folga / 2) {
                if (alturaEm(x + dx, z + dz) < Config.NIVEL_AGUA + 0.3f) return false;
            }
        }
        return true;
    }
}

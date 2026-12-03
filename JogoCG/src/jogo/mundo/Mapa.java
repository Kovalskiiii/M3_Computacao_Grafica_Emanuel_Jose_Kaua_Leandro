package jogo.mundo;

import jogo.Config;
import jogo.engine.LeitorJson;
import jogo.engine.Shader;
import jogo.engine.Textura;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.glEnableVertexAttribArray;
import static org.lwjgl.opengl.GL20.glVertexAttribPointer;
import static org.lwjgl.opengl.GL30.glBindVertexArray;
import static org.lwjgl.opengl.GL30.glGenVertexArrays;

/**
 * Eixos: o JSON vem como (X, Z, Y) do Quake, espelhado; GL = escala * (-jz, jy, -jx), igual aos MD2.
 * Colisão: folha da BSP com cluster < 0 é interior de parede (sólido).
 */
public class Mapa implements Cenario {
    private static final int FLOATS = 16; // pos3 st2 texOrigem2 texTam2 lm2 lmOrigem2 lmTam2 alfa1
    private static final int SURF_SKY = 4, SURF_WARP = 8, SURF_TRANS33 = 16, SURF_TRANS66 = 32, SURF_NODRAW = 128;

    private final float s = Config.ESCALA_MAPA;

    private final float[] planos;
    private final int[] noPlano, noFrente, noTras, folhaCluster;
    private final int raiz;
    private final float minY;

    private final Shader sh = new Shader("mapa.vert", "mapa.frag");
    private final Textura atlas, lightmap;
    private final int vaoOpaco, qtdOpaco, vaoTransp, qtdTransp;
    private final Ceu ceu;

    private final List<Ponto> inicios = new ArrayList<>();
    private final List<Vector3f> pontosInimigos = new ArrayList<>(), pontosItens = new ArrayList<>();

    @SuppressWarnings("unchecked")
    public Mapa(String nome) {
        String base = "assets/mapas/" + nome;
        Map<String, Object> d;
        try {
            d = (Map<String, Object>) LeitorJson.ler(Files.readString(Path.of(base + ".json")));
        } catch (IOException e) {
            throw new UncheckedIOException("Não achei o mapa " + base + ".json (copie de quake2-master/src/baseq2/maps)", e);
        }
        Map<String, Object> nodes = (Map<String, Object>) d.get("nodes");
        Map<String, Object> leaves = (Map<String, Object>) d.get("leaves");
        Map<String, Object> faces = (Map<String, Object>) d.get("faces");
        Map<String, Object> ti = (Map<String, Object>) d.get("textureInformation");
        Map<String, Object> li = (Map<String, Object>) d.get("lightmapInformation");
        Map<String, Object> models = (Map<String, Object>) d.get("models");
        Map<String, Object> folhasFaces = (Map<String, Object>) leaves.get("faces");

        planos = LeitorJson.floats(((Map<String, Object>) d.get("planes")).get("data"));
        noPlano = LeitorJson.ints(nodes.get("plane"));
        noFrente = LeitorJson.ints(nodes.get("front"));
        noTras = LeitorJson.ints(nodes.get("back"));
        folhaCluster = LeitorJson.ints(leaves.get("cluster"));
        int[] raizes = LeitorJson.ints(models.get("root"));
        raiz = raizes[0];
        minY = LeitorJson.floats(nodes.get("min"))[raiz * 3 + 1] * s;

        float[] vert = LeitorJson.floats(d.get("vertices"));
        int[] arestas = LeitorJson.ints(d.get("edges")), faceArestas = LeitorJson.ints(d.get("faceEdges"));
        int[] fOfs = LeitorJson.ints(((Map<String, Object>) faces.get("edges")).get("offset"));
        int[] fTam = LeitorJson.ints(((Map<String, Object>) faces.get("edges")).get("size"));
        int[] fTex = LeitorJson.ints(faces.get("textureInformation"));
        int[] fLuz = LeitorJson.ints(faces.get("lightmapInformation"));
        float[] tu = LeitorJson.floats(ti.get("u")), tv = LeitorJson.floats(ti.get("v"));
        int[] tx = LeitorJson.ints(ti.get("x")), ty = LeitorJson.ints(ti.get("y"));
        int[] tw = LeitorJson.ints(ti.get("w")), th = LeitorJson.ints(ti.get("h")), tFlags = LeitorJson.ints(ti.get("flags"));
        int[] lx = LeitorJson.ints(li.get("x")), ly = LeitorJson.ints(li.get("y"));
        int[] lw = LeitorJson.ints(li.get("w")), lh = LeitorJson.ints(li.get("h"));
        int[] ffPrimeira = LeitorJson.ints(folhasFaces.get("first")), ffQtd = LeitorJson.ints(folhasFaces.get("count"));
        int[] ffTabela = LeitorJson.ints(folhasFaces.get("table"));

        // faces a desenhar: as do mundo (modelo 0) e as dos submodelos que não são portas/gatilhos
        boolean[] usar = new boolean[fTex.length];
        marcarFaces(raiz, usar, ffPrimeira, ffQtd, ffTabela);
        List<Object> entidades = (List<Object>) d.get("entities");
        for (Object o : entidades) {
            Map<String, Object> e = (Map<String, Object>) o;
            String classe = (String) e.get("classname");
            Object modelo = e.get("model");
            if (modelo instanceof Number m && m.intValue() > 0 && m.intValue() < raizes.length && desenharSubmodelo(classe)) {
                marcarFaces(raizes[m.intValue()], usar, ffPrimeira, ffQtd, ffTabela);
            }
        }

        FloatLista opaco = new FloatLista(), transp = new FloatLista();
        int[] poli = new int[64];
        for (int f = 0; f < usar.length; f++) {
            if (!usar[f]) continue;
            int t = fTex[f], flags = tFlags[t];
            if ((flags & (SURF_SKY | SURF_NODRAW)) != 0) continue;
            int n = Math.min(fTam[f], poli.length);
            float minS = Float.MAX_VALUE, minT = Float.MAX_VALUE;
            for (int k = 0; k < n; k++) {
                int a = faceArestas[fOfs[f] + k];
                poli[k] = a < 0 ? arestas[-a * 2 + 1] : arestas[a * 2];
                minS = Math.min(minS, st(vert, poli[k], tu, t));
                minT = Math.min(minT, st(vert, poli[k], tv, t));
            }
            float alfa = (flags & SURF_TRANS33) != 0 ? 0.33f : (flags & SURF_TRANS66) != 0 ? 0.66f : 1f;
            boolean temLuz = (flags & (SURF_WARP | SURF_SKY)) == 0 && fLuz[f] >= 0 && fLuz[f] < lw.length;
            FloatLista destino = alfa < 1 ? transp : opaco;
            for (int k = 1; k + 1 < n; k++) {
                for (int v : new int[]{poli[0], poli[k], poli[k + 1]}) {
                    float ss = st(vert, v, tu, t), tt = st(vert, v, tv, t);
                    float jx = vert[v * 3], jy = vert[v * 3 + 1], jz = vert[v * 3 + 2];
                    int l = temLuz ? fLuz[f] : 0;
                    destino.add(-jz * s, jy * s, -jx * s,
                            ss, tt, tx[t], ty[t], tw[t], th[t],
                            (ss - (float) Math.floor(minS)) / 16f, (tt - (float) Math.floor(minT)) / 16f,
                            lx[l], ly[l], temLuz ? lw[l] : 0, temLuz ? lh[l] : 0,
                            alfa);
                }
            }
        }
        int[] vo = criarVao(opaco), vt = criarVao(transp);
        vaoOpaco = vo[0];
        qtdOpaco = vo[1];
        vaoTransp = vt[0];
        qtdTransp = vt[1];

        atlas = new Textura(base + ".png", false, Textura.Filtro.PIXELADO);
        lightmap = new Textura(base + ".light.png", false, Textura.Filtro.LINEAR);

        String nomeCeu = "unit1_";
        for (Object o : entidades) {
            Map<String, Object> e = (Map<String, Object>) o;
            String classe = (String) e.get("classname");
            if (classe.equals("worldspawn") && e.get("sky") instanceof String c) nomeCeu = c;
            if (!(e.get("origin") instanceof List<?>)) continue;
            float[] or = LeitorJson.floats(e.get("origin"));
            Vector3f p = new Vector3f(-or[2] * s, or[1] * s, -or[0] * s);
            Vector3f pes = new Vector3f(p.x, chao(p.x, p.y + 0.3f, p.z), p.z);
            if (pes.y < p.y - 5) pes.y = p.y - 24 * s; // não achou chão perto: usa a altura padrão do Quake
            float yaw = e.get("angle") instanceof Number a ? a.floatValue() : 0;
            if (classe.equals("info_player_start")) {
                if (e.get("targetname") == null) inicios.add(0, new Ponto(pes, yaw)); // o início "de verdade" primeiro
                else inicios.add(new Ponto(pes, yaw));
            } else if (classe.equals("info_player_deathmatch")) {
                inicios.add(new Ponto(pes, yaw));
                pontosInimigos.add(pes);
            } else if (classe.startsWith("monster_")) {
                pontosInimigos.add(pes);
            } else if (classe.startsWith("item_") || classe.startsWith("weapon_") || classe.startsWith("ammo_")) {
                pontosItens.add(pes);
            }
        }
        if (inicios.isEmpty()) throw new IllegalStateException("Mapa sem info_player_start: " + nome);
        if (pontosInimigos.isEmpty()) pontosInimigos.addAll(inicios.stream().map(Ponto::pes).toList());
        if (pontosItens.isEmpty()) pontosItens.addAll(pontosInimigos);
        // sem as 6 imagens do céu em assets/ceu, fica só a cor de fundo
        ceu = Files.exists(Path.of("assets/ceu/" + nomeCeu + "up.png")) ? new Ceu(nomeCeu) : null;
        if (ceu == null) System.out.println("Céu " + nomeCeu + " não encontrado em assets/ceu: usando cor sólida");

        System.out.printf("Mapa %s: %d triângulos opacos, %d translúcidos, %d pontos de bots, %d de itens, céu %s%n",
                nome, qtdOpaco / 3, qtdTransp / 3, pontosInimigos.size(), pontosItens.size(), nomeCeu);
    }

    /** Portas abrem passagem (sem colisão de submodelos, ficam "abertas"); gatilhos são invisíveis. */
    private static boolean desenharSubmodelo(String classe) {
        return !(classe.startsWith("func_door") || classe.startsWith("trigger_") || classe.equals("func_areaportal"));
    }

    private static float st(float[] vert, int v, float[] eixo, int t) {
        return vert[v * 3] * eixo[t * 4] + vert[v * 3 + 1] * eixo[t * 4 + 1] + vert[v * 3 + 2] * eixo[t * 4 + 2] + eixo[t * 4 + 3];
    }

    private void marcarFaces(int no, boolean[] usar, int[] primeira, int[] qtd, int[] tabela) {
        // percorre a árvore com uma pilha (sem recursão profunda)
        java.util.ArrayDeque<Integer> pilha = new java.util.ArrayDeque<>();
        pilha.push(no);
        while (!pilha.isEmpty()) {
            int i = pilha.pop();
            if (i < 0) {
                int folha = -(i + 1);
                for (int k = 0; k < qtd[folha]; k++) usar[tabela[primeira[folha] + k]] = true;
            } else {
                pilha.push(noFrente[i]);
                pilha.push(noTras[i]);
            }
        }
    }

    private int[] criarVao(FloatLista dados) {
        int vao = glGenVertexArrays();
        glBindVertexArray(vao);
        int vbo = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, dados.paraArray(), GL_STATIC_DRAW);
        int passo = FLOATS * Float.BYTES;
        int[] tamanhos = {3, 2, 2, 2, 2, 2, 2, 1};
        long ofs = 0;
        for (int a = 0; a < tamanhos.length; a++) {
            glVertexAttribPointer(a, tamanhos[a], GL_FLOAT, false, passo, ofs);
            glEnableVertexAttribArray(a);
            ofs += (long) tamanhos[a] * Float.BYTES;
        }
        glBindVertexArray(0);
        return new int[]{vao, dados.tamanho / FLOATS};
    }

    private int folha(float gx, float gy, float gz) {
        float jx = -gz / s, jy = gy / s, jz = -gx / s;
        int i = raiz;
        while (i >= 0) {
            int p = noPlano[i] * 4;
            float dist = jx * planos[p] + jy * planos[p + 1] + jz * planos[p + 2] - planos[p + 3];
            i = dist < 0 ? noTras[i] : noFrente[i];
        }
        return -(i + 1);
    }

    @Override public boolean solido(float x, float y, float z) { return folhaCluster[folha(x, y, z)] < 0; }

    @Override public float passo() { return 0.15f; } // paredes do Quake têm no mínimo ~8 unidades (0.48 aqui)

    @Override public float chao(float x, float yTopo, float z) {
        if (solido(x, yTopo, z)) return yTopo;
        float livre = yTopo;
        for (float y = yTopo - 0.1f; y > minY - 5; y -= 0.1f) {
            if (solido(x, y, z)) {
                float a = y, b = livre; // refina entre o sólido (a) e o livre (b)
                for (int k = 0; k < 6; k++) {
                    float m = (a + b) / 2;
                    if (solido(x, m, z)) a = m; else b = m;
                }
                return b;
            }
            livre = y;
        }
        return -1e9f;
    }

    /** Testa a coluna do corpo em 3 alturas (acima do degrau, meio, topo) e 8 pontos em volta. */
    @Override public boolean livre(float x, float pes, float z, float raio, float altura) {
        float[] alturas = {pes + Config.DEGRAU + 0.05f, pes + altura * 0.55f, pes + altura};
        for (float y : alturas) {
            if (solido(x, y, z)) return false;
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4;
                if (solido(x + (float) Math.cos(a) * raio, y, z + (float) Math.sin(a) * raio)) return false;
            }
        }
        return true;
    }

    @Override public boolean dentroDaArea(float x, float z) { return true; }

    @Override public float limiteQueda() { return minY - 10; }

    @Override public Ponto inicioJogador(Random rnd) {
        Ponto p = inicios.get(0); // spawn fixo: sempre o info_player_start principal do mapa
        return new Ponto(new Vector3f(p.pes()), p.yaw());
    }

    @Override public Vector3f pontoInimigo(Vector3f jogador, Random rnd) {
        Vector3f melhor = pontosInimigos.get(rnd.nextInt(pontosInimigos.size()));
        for (int k = 0; k < 20; k++) {
            Vector3f p = pontosInimigos.get(rnd.nextInt(pontosInimigos.size()));
            if (p.distance(jogador) > 25) return new Vector3f(p);
        }
        return new Vector3f(melhor);
    }

    @Override public Vector3f pontoItem(Random rnd) {
        return new Vector3f(pontosItens.get(rnd.nextInt(pontosItens.size())));
    }

    @Override public float[] corCeu() { return new float[]{0.08f, 0.08f, 0.1f}; }

    @Override public float[] neblina() { return new float[]{5000, 9000}; } // o Quake 2 não tem neblina

    @Override public void desenharCeu(Jogo jogo) { if (ceu != null) ceu.desenhar(jogo); }

    private void prepararMapa(Jogo jogo) {
        jogo.prepararShader(sh);
        sh.set("uAtlas", 0);
        sh.set("uLightmap", 1);
        sh.set("uAtlasTam", (float) atlas.largura, (float) atlas.altura);
        sh.set("uLightmapTam", (float) lightmap.largura, (float) lightmap.altura);
        atlas.usar(0);
        lightmap.usar(1);
    }

    @Override public void desenharOpaco(Jogo jogo) {
        prepararMapa(jogo);
        glBindVertexArray(vaoOpaco);
        glDrawArrays(GL_TRIANGLES, 0, qtdOpaco);
    }

    @Override public void desenharTransparente(Jogo jogo) {
        if (qtdTransp == 0) return;
        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        glDepthMask(false);
        prepararMapa(jogo);
        glBindVertexArray(vaoTransp);
        glDrawArrays(GL_TRIANGLES, 0, qtdTransp);
        glDepthMask(true);
        glDisable(GL_BLEND);
    }

    /** ArrayList<Float> sem boxing. */
    private static final class FloatLista {
        float[] dados = new float[1 << 16];
        int tamanho = 0;

        void add(float... vs) {
            if (tamanho + vs.length > dados.length) dados = java.util.Arrays.copyOf(dados, dados.length * 2);
            System.arraycopy(vs, 0, dados, tamanho, vs.length);
            tamanho += vs.length;
        }

        float[] paraArray() { return java.util.Arrays.copyOf(dados, Math.max(tamanho, FLOATS)); }
    }
}

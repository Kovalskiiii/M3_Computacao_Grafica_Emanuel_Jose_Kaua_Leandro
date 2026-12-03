package jogo.mundo;

import org.joml.Vector3f;

import java.util.Random;

/** Terreno ou mapa. Tudo em unidades de mundo e eixos do OpenGL (Y para cima). */
public interface Cenario {
    /** Um ponto de nascimento: posição dos pés e para onde olha (yaw, 0 = -Z). */
    record Ponto(Vector3f pes, float yaw) {}

    /**
     * Altura do chão logo abaixo de (x, yTopo, z), procurando de yTopo para baixo.
     * Num mapa fechado sempre existe um chão (fora do mapa é sólido).
     */
    float chao(float x, float yTopo, float z);

    boolean solido(float x, float y, float z);

    /** Tamanho do passo da marcha ao testar segmentos: menor que a parede mais fina. */
    float passo();

    /**
     * Um corpo com os pés em (x, pes, z), raio e altura dados, cabe nessa posição?
     * (paredes, água funda, borda do mapa)
     */
    boolean livre(float x, float pes, float z, float raio, float altura);

    /** false quando o jogador está fora da área de jogo (perde vida aos poucos). */
    boolean dentroDaArea(float x, float z);

    /** Abaixo desta altura o jogador caiu para fora do mundo. */
    float limiteQueda();

    Ponto inicioJogador(Random rnd);

    /** Pés de um bot novo, longe o bastante do jogador. */
    Vector3f pontoInimigo(Vector3f jogador, Random rnd);

    /** Pés de um item novo. */
    Vector3f pontoItem(Random rnd);

    /** Céu (skybox) antes de tudo; o terreno usa só a cor de fundo. */
    void desenharCeu(Jogo jogo);

    void desenharOpaco(Jogo jogo);

    /** Superfícies semitransparentes (água), depois dos modelos. */
    void desenharTransparente(Jogo jogo);

    float[] corCeu();

    /** {início, fim} da neblina. */
    float[] neblina();

    /**
     * Primeiro ponto do segmento a→b que está dentro de algo sólido (marchando em passos),
     * ou null se o caminho está livre.
     */
    default Vector3f colisaoSegmento(Vector3f a, Vector3f b) {
        float dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 1e-6f) return solido(a.x, a.y, a.z) ? new Vector3f(a) : null;
        int n = Math.max(1, (int) Math.ceil(dist / passo()));
        for (int k = 1; k <= n; k++) {
            float t = (float) k / n;
            float x = a.x + dx * t, y = a.y + dy * t, z = a.z + dz * t;
            if (solido(x, y, z)) return new Vector3f(x, y, z);
        }
        return null;
    }

    default boolean visivel(Vector3f a, Vector3f b) {
        return colisaoSegmento(a, b) == null;
    }
}

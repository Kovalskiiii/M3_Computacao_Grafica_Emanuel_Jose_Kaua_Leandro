package jogo.mundo;

import jogo.engine.Textura;
import org.joml.Vector3f;

/** Sprite animado desenhado como billboard; subir > 0 faz o sprite subir (fumaça). */
public class Explosao extends Entidade {
    private final Textura[] quadros;
    private final float tamanho, duracao, rot, subir;
    private final float r, g, b;
    private float t = 0;

    public Explosao(Textura[] quadros, Vector3f p, float tamanho, float duracao, float rot, float subir,
                    float r, float g, float b) {
        this.quadros = quadros;
        pos.set(p);
        this.tamanho = tamanho;
        this.duracao = duracao;
        this.rot = rot;
        this.subir = subir;
        this.r = r;
        this.g = g;
        this.b = b;
    }

    @Override
    public void atualizar(float dt, Jogo jogo) {
        t += dt;
        pos.y += subir * dt;
        if (t >= duracao) vivo = false;
    }

    @Override
    public void desenhar(Jogo jogo) {
        float k = Math.min(t / duracao, 0.999f);
        Textura tex = quadros[(int) (k * quadros.length)];
        float alfa = quadros.length > 3 ? 1 : 1 - k * k; // sequências curtas somem aos poucos
        jogo.desenharBillboard(tex, pos, tamanho * (0.8f + 0.4f * k), rot, r, g, b, alfa);
    }
}

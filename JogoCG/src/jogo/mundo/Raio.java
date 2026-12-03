package jogo.mundo;

import org.joml.Vector3f;

public class Raio extends Entidade {
    private static final float DURACAO = 0.8f;
    private final Vector3f a = new Vector3f(), dir = new Vector3f(), u = new Vector3f(), w = new Vector3f();
    private final float comprimento, r, g, b;
    private float t;
    private final Vector3f p = new Vector3f();

    public Raio(Vector3f inicio, Vector3f fim, float r, float g, float b) {
        a.set(inicio);
        dir.set(fim).sub(inicio);
        comprimento = dir.length();
        if (comprimento > 0) dir.div(comprimento);
        // dois vetores perpendiculares ao raio para montar a espiral
        Vector3f ref = Math.abs(dir.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
        dir.cross(ref, u).normalize();
        dir.cross(u, w).normalize();
        pos.set(inicio).add(fim).mul(0.5f);
        this.r = r;
        this.g = g;
        this.b = b;
    }

    @Override
    public void atualizar(float dt, Jogo jogo) {
        t += dt;
        if (t >= DURACAO) vivo = false;
    }

    @Override
    public void desenhar(Jogo jogo) {
        float alfa = 1 - t / DURACAO;
        float raioEspiral = 0.25f + t * 0.8f;
        for (float s = 0; s < comprimento; s += 0.7f) {
            p.set(a).fma(s, dir);
            jogo.desenharBillboard(jogo.texTiro, p, 0.35f, 0, 1, 1, 1, alfa);
            float ang = s * 1.6f;
            p.fma((float) Math.cos(ang) * raioEspiral, u).fma((float) Math.sin(ang) * raioEspiral, w);
            jogo.desenharBillboard(jogo.texTiro, p, 0.45f, ang, r, g, b, alfa * 0.8f);
        }
    }
}

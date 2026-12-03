package jogo.mundo;

import org.joml.Vector3f;

public abstract class Entidade {
    public final Vector3f pos = new Vector3f();
    public final Vector3f vel = new Vector3f();
    public float raio = 1;
    public float vida = 100;
    public boolean vivo = true;
    /** Tempo restante do "piscar" de quando leva dano. */
    public float piscar = 0;

    public abstract void atualizar(float dt, Jogo jogo);

    public abstract void desenhar(Jogo jogo);

    public void levarDano(float dano, Jogo jogo) {
        vida -= dano;
        piscar = 0.12f;
        if (vida <= 0 && vivo) {
            vivo = false;
            aoMorrer(jogo);
        }
    }

    protected void aoMorrer(Jogo jogo) {}

    /** Colisão esfera x esfera: dist² < (r1 + r2)². */
    public boolean colide(Entidade o) {
        float r = raio + o.raio;
        return pos.distanceSquared(o.pos) < r * r;
    }

    /**
     * Colisão de um segmento (posição anterior -> atual de um projétil rápido) com esta esfera.
     * Evita que o tiro "atravesse" o alvo entre dois quadros.
     */
    public boolean colideSegmento(Vector3f a, Vector3f b, float raioExtra) {
        float abx = b.x - a.x, aby = b.y - a.y, abz = b.z - a.z;
        float len2 = abx * abx + aby * aby + abz * abz;
        float t = len2 == 0 ? 0 : ((pos.x - a.x) * abx + (pos.y - a.y) * aby + (pos.z - a.z) * abz) / len2;
        t = Math.max(0, Math.min(1, t));
        float cx = a.x + abx * t - pos.x, cy = a.y + aby * t - pos.y, cz = a.z + abz * t - pos.z;
        float r = raio + raioExtra;
        return cx * cx + cy * cy + cz * cz < r * r;
    }
}

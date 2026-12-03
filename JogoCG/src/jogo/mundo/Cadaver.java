package jogo.mundo;

import jogo.engine.Animacao;
import jogo.engine.ModeloMD2;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class Cadaver extends Entidade {
    private static final float DURACAO = 7f, AFUNDAR = 2f;
    private final ModeloMD2 modelo;
    private final Animacao morte;
    private final float yaw, pe, escala;
    private final float[] cor;
    private float t;
    private final int[] q = new int[2];
    private final Matrix4f matriz = new Matrix4f();

    public Cadaver(ModeloMD2 modelo, Animacao morte, Vector3f centro, float alturaCentro, float pe,
                   float escala, float yaw, float[] cor) {
        this.modelo = modelo;
        this.morte = morte;
        pos.set(centro).sub(0, alturaCentro, 0); // pés
        this.pe = pe;
        this.escala = escala;
        this.yaw = yaw;
        this.cor = cor;
    }

    @Override
    public void atualizar(float dt, Jogo jogo) {
        t += dt;
        if (t > DURACAO) vivo = false;
    }

    @Override
    public void desenhar(Jogo jogo) {
        float afundar = Math.max(0, t - (DURACAO - AFUNDAR)) * 1.5f;
        matriz.translation(pos.x, pos.y + pe - afundar, pos.z).rotateY(yaw).scale(escala);
        float k = morte.quadro(t, q);
        jogo.desenharMD2(modelo, matriz, q[0], q[1], k, cor[0], cor[1], cor[2], 0);
    }
}

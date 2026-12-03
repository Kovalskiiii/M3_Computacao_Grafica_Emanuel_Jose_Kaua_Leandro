package jogo.mundo;

import jogo.Config;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/** CD: atravessa os bots (cada um leva dano uma vez) e ricocheteia nas paredes e no chão. */
public class Projetil extends Entidade {
    public enum Tipo { BALA, FOGUETE, CD }

    public final Tipo tipo;
    public final boolean doJogador;
    private final float dano;
    private float tempoVida;
    private final Vector3f anterior = new Vector3f();
    private float giro, fumaca;
    private final Matrix4f matriz = new Matrix4f();
    private final Quaternionf rot = new Quaternionf();
    private static final Vector3f FRENTE_MODELO = new Vector3f(0, 0, -1);
    private int ricochetes = Config.RICOCHETES_CD;
    private final Set<Entidade> atingidos = new HashSet<>();

    public Projetil(Tipo tipo, Vector3f origem, Vector3f velocidade, boolean doJogador, float dano) {
        this.tipo = tipo;
        pos.set(origem);
        vel.set(velocidade);
        this.doJogador = doJogador;
        this.dano = dano;
        raio = switch (tipo) { case FOGUETE -> 0.6f; case CD -> 0.7f; default -> 0.3f; };
        tempoVida = switch (tipo) { case FOGUETE -> 6f; case CD -> 4f; default -> 2.5f; };
    }

    @Override
    public void atualizar(float dt, Jogo jogo) {
        anterior.set(pos);
        pos.fma(dt, vel);
        giro += dt * 12;
        tempoVida -= dt;
        if (tempoVida <= 0) { vivo = false; return; }

        if (tipo == Tipo.FOGUETE) {
            fumaca -= dt;
            if (fumaca <= 0) {
                fumaca = 0.04f;
                jogo.fumaca(anterior);
            }
        }

        Vector3f bateu = jogo.cenario.colisaoSegmento(anterior, pos);
        if (bateu != null && tipo == Tipo.CD && ricochetes > 0) {
            ricochetear(jogo);
            return;
        }
        if (bateu != null) {
            pos.set(bateu).lerp(anterior, 0.05f); // recua um pouco para a explosão não ficar dentro da parede
            impacto(jogo, null);
            return;
        }

        if (doJogador) {
            for (Inimigo e : jogo.inimigos) if (acertou(e, jogo)) return;
        } else {
            acertou(jogo.jogador, jogo);
        }
    }

    /**
     * Reflete a velocidade na superfície atingida. A normal é estimada testando cada eixo
     * separado: se andar só em X a partir do último ponto livre já entra no sólido, a parede
     * é perpendicular a X e vx inverte (idem Y e Z). Funciona para paredes, chão, teto e
     * cantos do mapa e, de forma aproximada, no relevo do terreno.
     */
    private void ricochetear(Jogo jogo) {
        Cenario c = jogo.cenario;
        Vector3f d = new Vector3f(pos).sub(anterior);
        boolean bx = c.solido(anterior.x + d.x, anterior.y, anterior.z);
        boolean by = c.solido(anterior.x, anterior.y + d.y, anterior.z);
        boolean bz = c.solido(anterior.x, anterior.y, anterior.z + d.z);
        if (!bx && !by && !bz) bx = by = bz = true; // quina: volta pelo mesmo caminho
        if (bx) vel.x = -vel.x;
        if (by) vel.y = -vel.y;
        if (bz) vel.z = -vel.z;
        pos.set(anterior);
        ricochetes--;
        atingidos.clear(); // na volta pode acertar de novo quem já levou
        jogo.faisca(new Vector3f(pos));
    }

    private boolean acertou(Entidade e, Jogo jogo) {
        if (!e.vivo || !e.colideSegmento(anterior, pos, raio)) return false;
        if (tipo == Tipo.CD) { // corta e segue em frente
            if (atingidos.add(e)) {
                e.levarDano(dano, jogo);
                jogo.faisca(new Vector3f(pos));
            }
            return false;
        }
        impacto(jogo, e);
        return true;
    }

    private void impacto(Jogo jogo, Entidade atingido) {
        vivo = false;
        if (tipo == Tipo.FOGUETE) {
            jogo.explosaoEmArea(pos, Config.RAIO_FOGUETE, dano, doJogador);
        } else {
            if (atingido != null) atingido.levarDano(dano, jogo);
            jogo.faisca(pos);
        }
    }

    /** Foguete e CD são modelos 3D: desenhados na passada dos MD2. */
    public void desenharModelo(Jogo jogo) {
        if (tipo == Tipo.CD) {
            // o CD do Quake fica em pé (disco no plano XY, centro 13.6 acima da origem):
            // centraliza, deita (rotateX) e gira em volta do eixo vertical
            matriz.translation(pos).rotateY(giro * 2.5f).rotateX((float) Math.PI / 2)
                    .scale(Config.ESCALA_CD).translate(0, -13.6f, 0);
            jogo.desenharMD2(jogo.modeloCd, matriz, 0, 0, 0, 1, 1, 1, 0.35f);
            return;
        }
        if (tipo != Tipo.FOGUETE) return;
        rot.rotationTo(FRENTE_MODELO, new Vector3f(vel).normalize());
        matriz.translation(pos).rotate(rot).rotateZ(giro * 0.3f).scale(0.09f);
        jogo.desenharMD2(jogo.modeloFoguete, matriz, 0, 0, 0, 1, 1, 1, 0.2f);
    }

    @Override
    public void desenhar(Jogo jogo) {
        if (tipo == Tipo.CD) {
            jogo.desenharBillboard(jogo.texTiro, pos, 1.6f, giro, 0.5f, 0.8f, 1f, 0.5f); // brilho prateado
        } else if (tipo == Tipo.FOGUETE) {
            jogo.desenharBillboard(jogo.texTiro, pos, 1.2f, giro, 1f, 0.6f, 0.2f, 1f); // brilho do motor
        } else if (doJogador) {
            jogo.desenharBillboard(jogo.texTiro, pos, 0.6f, giro, 1f, 0.85f, 0.4f, 1f);
        } else {
            jogo.desenharBillboard(jogo.texTiro, pos, 1.1f, giro, 1f, 0.35f, 0.2f, 1f);
        }
    }
}

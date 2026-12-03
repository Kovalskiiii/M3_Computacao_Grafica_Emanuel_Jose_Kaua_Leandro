package jogo.mundo;

import jogo.engine.Animacao;
import jogo.engine.ModeloMD2;
import jogo.engine.Textura;
import org.joml.Vector3f;

/** pegada e boca (encaixe em terceira pessoa) saem da caixa envolvente do quadro "parada". */
public class Arma {
    public enum Disparo { CHUMBO, BALA, FOGUETE, RAIL, CD }

    public final String nome;
    public final ModeloMD2 modelo;
    public final Textura icone;
    public final Animacao sacar, tiro, parada;
    public final Disparo disparo;
    public final float cadencia, dano, espalhamento;
    public final int projeteis;
    public final boolean automatica;
    public final Vector3f pegada = new Vector3f(), boca = new Vector3f();

    public Arma(String nome, ModeloMD2 modelo, Textura icone, Animacao sacar, Animacao tiro, Animacao parada,
                Disparo disparo, float cadencia, float dano, int projeteis, float espalhamento, boolean automatica) {
        this.nome = nome;
        this.modelo = modelo;
        this.icone = icone;
        this.sacar = sacar;
        this.tiro = tiro;
        this.parada = parada;
        this.disparo = disparo;
        this.cadencia = cadencia;
        this.dano = dano;
        this.projeteis = projeteis;
        this.espalhamento = espalhamento;
        this.automatica = automatica;

        float[] l = modelo.limites(parada.inicio()); // frente do modelo = -Z
        float cx = (l[0] + l[3]) / 2, cy = (l[1] + l[4]) / 2;
        pegada.set(cx, cy, l[5] - (l[5] - l[2]) * 0.3f);
        boca.set(cx, cy + (l[4] - l[1]) * 0.15f, l[2]);
    }
}

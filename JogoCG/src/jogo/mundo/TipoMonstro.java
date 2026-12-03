package jogo.mundo;

import jogo.engine.Animacao;
import jogo.engine.ModeloMD2;

/** RAIL: mira onde o jogador estava no início do ataque e dispara no meio da animação. */
public record TipoMonstro(
        String nome, ModeloMD2 modelo, float escala,
        Animacao parado, Animacao correr, Animacao ataque, Animacao dor, Animacao morte,
        float vida, float velocidade, Ataque tipoAtaque, int tirosPorAtaque, float dano,
        float recargaMin, float recargaMax, int pontos, float[] cor) {
    public enum Ataque { RAJADA, RAIL }

    /** Distância dos pés (z = -24 no Quake) até a origem do modelo, em unidades de mundo. */
    public float pe() { return -modelo.limites(parado.inicio())[1] * escala; }

    /** Altura do centro do corpo acima dos pés (usada na colisão e de onde saem os tiros). */
    public float centro() { return 30 * escala; }

    public float raio() { return 26 * escala; }
}

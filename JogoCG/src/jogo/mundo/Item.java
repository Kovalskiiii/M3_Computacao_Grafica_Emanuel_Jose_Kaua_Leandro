package jogo.mundo;

import jogo.Config;
import jogo.engine.ModeloMD2;
import jogo.engine.Textura;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class Item extends Entidade {
    /**
     * Tipo de item: modelo, ícone para o aviso no HUD, quanto cura e o limite (mega passa de 100),
     * e segundos de combustível de jetpack (0 = item de cura).
     */
    public record Tipo(String nome, ModeloMD2 modelo, Textura icone, int cura, int limite, float escala, float chance,
                       float combustivel) {
        public Tipo(String nome, ModeloMD2 modelo, Textura icone, int cura, int limite, float escala, float chance) {
            this(nome, modelo, icone, cura, limite, escala, chance, 0);
        }

        public boolean jetpack() { return combustivel > 0; }

        /** Número mostrado no aviso do HUD: vida curada ou segundos de voo. */
        public int valorAviso() { return jetpack() ? Math.round(combustivel) : cura; }
    }

    public final Tipo tipo;
    private final float yBase, fase;
    private float tempo;
    private final Matrix4f matriz = new Matrix4f();

    public Item(Tipo tipo, Vector3f p) {
        this.tipo = tipo;
        pos.set(p);
        yBase = p.y;
        fase = p.x * 0.37f;
        raio = 2.2f;
    }

    @Override
    public void atualizar(float dt, Jogo jogo) {
        tempo += dt;
        pos.y = yBase + (float) Math.sin(tempo * 2 + fase) * 0.35f;

        Jogador j = jogo.jogador;
        if (!j.vivo || !colide(j)) return;
        if (tipo.jetpack()) {
            if (j.combustivel >= Config.JETPACK_MAX) return; // tanque cheio: deixa no chão
            j.combustivel = Math.min(Config.JETPACK_MAX, j.combustivel + tipo.combustivel());
        } else {
            if (j.vida >= tipo.limite()) return;
            j.vida = Math.min(tipo.limite(), j.vida + tipo.cura());
        }
        vivo = false;
        jogo.itemPego(this);
    }

    @Override
    public void desenhar(Jogo jogo) {
        float brilho = 0.1f + 0.1f * (float) Math.sin(tempo * 4);
        matriz.translation(pos).rotateY(tempo * 1.8f).scale(tipo.escala());
        jogo.desenharMD2(tipo.modelo(), matriz, 0, 0, 0, 1, 1, 1, brilho);
    }
}

package jogo.engine;

public record Animacao(int inicio, int fim, float fps, boolean repetir) {
    public float duracao() { return (fim - inicio + 1) / fps; }

    public boolean terminou(float t) { return !repetir && t * fps >= fim - inicio; }

    /** Escreve em q[0], q[1] os quadros A e B no tempo t e devolve o fator de mistura (0..1). */
    public float quadro(float t, int[] q) {
        int n = fim - inicio + 1;
        float f = Math.max(0, t) * fps;
        if (repetir) {
            f %= n;
            int i = (int) f;
            q[0] = inicio + i;
            q[1] = inicio + (i + 1) % n;
            return f - i;
        }
        if (f >= n - 1) {
            q[0] = q[1] = fim;
            return 0;
        }
        int i = (int) f;
        q[0] = inicio + i;
        q[1] = inicio + i + 1;
        return f - i;
    }
}

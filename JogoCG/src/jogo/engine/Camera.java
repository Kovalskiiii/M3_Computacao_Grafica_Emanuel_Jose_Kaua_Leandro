package jogo.engine;

import org.joml.Matrix4f;
import org.joml.Vector3f;

public class Camera {
    public final Vector3f posicao = new Vector3f(0, 50, 50);
    public final Vector3f alvo = new Vector3f();
    public final Vector3f cima = new Vector3f(0, 1, 0);

    public final Matrix4f view = new Matrix4f();
    public final Matrix4f projecao = new Matrix4f();

    /** Eixos da câmera em coordenadas de mundo (usados para virar os billboards para a tela). */
    public final Vector3f direita = new Vector3f(1, 0, 0);
    public final Vector3f cimaTela = new Vector3f(0, 1, 0);

    public void perspectiva(float fovGraus, float aspecto, float near, float far) {
        projecao.setPerspective((float) Math.toRadians(fovGraus), aspecto, near, far);
    }

    public void atualizar() {
        view.setLookAt(posicao, alvo, cima);
        view.positiveX(direita);
        view.positiveY(cimaTela);
    }

    /**
     * Câmera de perseguição suave: vai até "desejada" e olha para "olharPara".
     * suavidade maior = segue mais rápido.
     */
    public void seguir(Vector3f desejada, Vector3f olharPara, Vector3f cimaDesejado, float suavidade, float dt) {
        float t = 1f - (float) Math.exp(-suavidade * dt);
        posicao.lerp(desejada, t);
        alvo.lerp(olharPara, Math.min(1, t * 2));
        cima.lerp(cimaDesejado, t).normalize();
        atualizar();
    }
}

package jogo.mundo;

import jogo.Config;
import jogo.engine.Animacao;
import jogo.engine.Entrada;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

import static org.lwjgl.glfw.GLFW.*;

/** pos = centro do corpo; os pés ficam em pos.y - BIXO_CENTRO. Frente = -Z, cima = +Y. */
public class Jogador extends Entidade {
    public float yaw, pitch;
    public final Vector3f frente = new Vector3f(0, 0, -1);   // horizontal
    public final Vector3f direita = new Vector3f(1, 0, 0);
    public final Vector3f mira = new Vector3f(0, 0, -1);     // frente com o pitch
    public boolean andando;

    private float velY;
    private boolean noChao;
    /** Segundos de voo de jetpack que restam; voando = o jato está ligado neste quadro. */
    public float combustivel;
    public boolean voando;
    private float fumacaJato;
    private float recargaTiro;
    private boolean gatilhoAnterior;
    private final Random rnd = new Random();

    public int armaAtual = 0;

    public Animacao animCorpo = Config.BIXO_PARADO, animArma;
    public float tempoCorpo, tempoArma;
    private final int[] q = new int[2];

    public final Matrix4f matrizCorpo = new Matrix4f(), matrizArma = new Matrix4f();
    public final Vector3f mao = new Vector3f(), boca = new Vector3f();
    private final Vector3f tmp = new Vector3f();

    public Jogador() {
        raio = Config.BIXO_RAIO;
    }

    public void renascer(Vector3f pes, float yaw, Jogo jogo) {
        pos.set(pes).add(0, Config.BIXO_CENTRO, 0);
        this.yaw = yaw;
        pitch = 0;
        vel.zero();
        velY = 0;
        combustivel = 0;
        voando = false;
        vida = 100;
        vivo = true;
        piscar = 0;
        selecionar(armaAtual, jogo);
        atualizarEixos();
    }

    public Arma arma(Jogo jogo) { return jogo.armas.get(armaAtual); }

    /** De onde sai a chama do jetpack: atrás e embaixo do corpo. */
    public Vector3f bocalJato(Vector3f dest) {
        return dest.set(pos).fma(-0.8f, frente).add(0, -1.2f, 0);
    }

    public void selecionar(int i, Jogo jogo) {
        armaAtual = Math.floorMod(i, jogo.armas.size());
        animArma = arma(jogo).sacar;
        tempoArma = 0;
        recargaTiro = arma(jogo).sacar.duracao();
    }

    private void atualizarEixos() {
        float s = (float) Math.sin(yaw), c = (float) Math.cos(yaw);
        frente.set(-s, 0, -c);
        direita.set(c, 0, -s);
        float cp = (float) Math.cos(pitch);
        mira.set(-s * cp, (float) Math.sin(pitch), -c * cp);
    }

    public float pes() { return pos.y - Config.BIXO_CENTRO; }

    @Override
    public void atualizar(float dt, Jogo jogo) {
        if (!vivo) return;
        Entrada in = jogo.entrada;

        for (int i = 0; i < jogo.armas.size(); i++) {
            if (in.apertou(GLFW_KEY_1 + i) && i != armaAtual) selecionar(i, jogo);
        }
        if (in.rolagem() != 0) selecionar(armaAtual - (int) Math.signum(in.rolagem()), jogo);

        yaw -= in.mouseDx() * Config.SENS_MOUSE + in.eixo(GLFW_KEY_RIGHT, GLFW_KEY_LEFT) * Config.GIRO_TECLADO * dt;
        pitch -= in.mouseDy() * Config.SENS_MOUSE + in.eixo(GLFW_KEY_UP, GLFW_KEY_DOWN) * Config.GIRO_TECLADO * dt;
        pitch = Math.max(-0.7f, Math.min(0.9f, pitch));
        atualizarEixos();

        float f = in.eixo(GLFW_KEY_S, GLFW_KEY_W), l = in.eixo(GLFW_KEY_A, GLFW_KEY_D);
        vel.set(frente).mul(f).fma(l, direita);
        andando = vel.lengthSquared() > 0;
        if (andando) vel.normalize(in.segurando(GLFW_KEY_LEFT_SHIFT) ? Config.VEL_CORRER : Config.VEL_ANDAR);
        float nx = pos.x + vel.x * dt, nz = pos.z + vel.z * dt;
        if (!podePisar(jogo, pos.x, pos.z)) {
            pos.x = nx; // preso dentro de algo (não deveria acontecer): deixa sair
            pos.z = nz;
        } else if (podePisar(jogo, nx, nz)) {
            pos.x = nx;
            pos.z = nz;
        } else if (podePisar(jogo, nx, pos.z)) {
            pos.x = nx;
        } else if (podePisar(jogo, pos.x, nz)) {
            pos.z = nz;
        }

        if (noChao && in.apertou(GLFW_KEY_SPACE)) {
            velY = Config.VEL_PULO;
            noChao = false;
        }
        // jetpack: no ar, segurando Espaço, empurra para cima enquanto houver combustível
        // (o "apertou" acima já tirou do chão; segurar continua a subida)
        voando = !noChao && combustivel > 0 && in.segurando(GLFW_KEY_SPACE);
        if (voando) {
            combustivel = Math.max(0, combustivel - dt);
            velY = Math.min(Config.JETPACK_VEL_MAX, velY + Config.JETPACK_EMPUXO * dt);
            fumacaJato -= dt;
            if (fumacaJato <= 0) {
                fumacaJato = 0.06f;
                jogo.fumaca(bocalJato(new Vector3f()));
            }
        }
        // o chão é procurado ANTES de cair: mesmo uma queda rápida não atravessa o piso
        float chao = jogo.cenario.chao(pos.x, pes() + Config.DEGRAU, pos.z);
        velY -= Config.GRAVIDADE * dt;
        pos.y += velY * dt;
        if (velY > 0 && jogo.cenario.solido(pos.x, pes() + Config.ALTURA_CORPO, pos.z)) velY = 0; // bateu a cabeça
        noChao = pes() <= chao + 0.05f && velY <= 0;
        if (pes() <= chao) {
            pos.y = chao + Config.BIXO_CENTRO;
            velY = 0;
        }
        vel.y = velY;

        Animacao desejada = andando ? Config.BIXO_ANDAR : Config.BIXO_PARADO;
        if (animCorpo != desejada) { animCorpo = desejada; tempoCorpo = 0; }
        float ritmo = andando && in.segurando(GLFW_KEY_LEFT_SHIFT) ? 1.7f : 1f;
        tempoCorpo += dt * ritmo;

        Arma arma = arma(jogo);
        tempoArma += dt;
        if (animArma != arma.parada && animArma.terminou(tempoArma)) { animArma = arma.parada; tempoArma = 0; }

        atualizarMatrizes(jogo);

        // --- gatilho (armas automáticas atiram enquanto segura; as outras, um tiro por clique)
        recargaTiro -= dt;
        boolean gatilho = in.botao(GLFW_MOUSE_BUTTON_LEFT) || in.segurando(GLFW_KEY_J) || in.segurando(GLFW_KEY_LEFT_CONTROL);
        boolean podeApertar = arma.automatica || !gatilhoAnterior || recargaTiro < -0.15f;
        if (gatilho && podeApertar && recargaTiro <= 0) atirar(arma, jogo);
        gatilhoAnterior = gatilho;

        // --- fora da área do mapa: perde vida aos poucos; caiu para fora do mundo: morre
        if (!jogo.cenario.dentroDaArea(pos.x, pos.z)) levarDano(15 * dt, jogo);
        if (pes() < jogo.cenario.limiteQueda()) levarDano(1000, jogo);

        if (piscar > 0) piscar -= dt;
    }

    private void atirar(Arma arma, Jogo jogo) {
        recargaTiro = arma.cadencia;
        animArma = arma.tiro;
        tempoArma = 0;
        Vector3f origem = jogo.cameraPrimeiraPessoa() ? jogo.bocaPrimeiraPessoa() : new Vector3f(boca);
        Vector3f dir = jogo.pontoMirado().sub(origem).normalize();

        switch (arma.disparo) {
            case CHUMBO, BALA -> {
                for (int i = 0; i < arma.projeteis; i++) {
                    Vector3f v = espalhar(dir, arma.espalhamento).mul(Config.VEL_TIRO * (0.9f + rnd.nextFloat() * 0.2f));
                    jogo.disparar(new Projetil(Projetil.Tipo.BALA, new Vector3f(origem), v, true, arma.dano));
                }
            }
            case FOGUETE -> jogo.disparar(new Projetil(Projetil.Tipo.FOGUETE, new Vector3f(origem),
                    new Vector3f(dir).mul(Config.VEL_FOGUETE), true, arma.dano));
            case CD -> jogo.disparar(new Projetil(Projetil.Tipo.CD, new Vector3f(origem),
                    new Vector3f(dir).mul(Config.VEL_CD), true, arma.dano));
            case RAIL -> {
                // raio instantâneo: atravessa todos os inimigos no caminho até bater no chão
                Vector3f fim = jogo.fimDoRaio(origem, dir, 400);
                for (Inimigo e : jogo.inimigos) {
                    if (e.vivo && e.colideSegmento(origem, fim, 0.2f)) {
                        e.levarDano(arma.dano, jogo);
                        jogo.faisca(new Vector3f(e.pos));
                    }
                }
                jogo.criarRaio(origem, fim, 0.3f, 0.5f, 1f);
            }
        }
        jogo.clarao(origem, jogo.cameraPrimeiraPessoa() ? 0.6f : 1.4f);
    }

    private Vector3f espalhar(Vector3f dir, float e) {
        return new Vector3f(dir).add(
                (float) rnd.nextGaussian() * e, (float) rnd.nextGaussian() * e, (float) rnd.nextGaussian() * e).normalize();
    }

    private boolean podePisar(Jogo jogo, float x, float z) {
        return jogo.cenario.livre(x, pes(), z, Config.RAIO_PAREDE, Config.ALTURA_CORPO);
    }

    /** Matriz do corpo, posição da mão (vértice da ponta do braço direito) e matriz/boca da arma. */
    public void atualizarMatrizes(Jogo jogo) {
        matrizCorpo.translation(pos.x, pes() + Config.BIXO_PE, pos.z).rotateY(yaw).scale(Config.ESCALA_BIXO);
        float t = animCorpo.quadro(tempoCorpo, q);
        jogo.modeloBixo.ponto(jogo.verticeMaoDireita, q[0], q[1], t, mao);
        matrizCorpo.transformPosition(mao);

        // a arma fica presa na mão, apontando para a mira (yaw + pitch)
        Arma arma = arma(jogo);
        matrizArma.translation(mao).rotateY(yaw).rotateX(pitch).scale(Config.ESCALA_ARMA)
                .translate(-arma.pegada.x, -arma.pegada.y, -arma.pegada.z);
        matrizArma.transformPosition(tmp.set(arma.boca), boca);
    }

    @Override
    protected void aoMorrer(Jogo jogo) {
        jogo.criarCadaver(jogo.modeloBixo, Config.BIXO_MORTE, pos, Config.BIXO_CENTRO, Config.BIXO_PE,
                Config.ESCALA_BIXO, yaw, new float[]{1, 1, 1});
        jogo.jogadorMorreu();
    }

    @Override
    public void desenhar(Jogo jogo) {
        if (!vivo || jogo.cameraPrimeiraPessoa()) return;
        float brilho = piscar > 0 ? 0.6f : 0;
        float t = animCorpo.quadro(tempoCorpo, q);
        jogo.desenharMD2(jogo.modeloBixo, matrizCorpo, q[0], q[1], t, 1, 1, 1, brilho);
        t = animArma.quadro(tempoArma, q);
        jogo.desenharMD2(arma(jogo).modelo, matrizArma, q[0], q[1], t, 1, 1, 1, brilho);
    }
}

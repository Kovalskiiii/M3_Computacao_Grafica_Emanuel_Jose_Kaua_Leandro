package jogo.mundo;

import jogo.Config;
import jogo.engine.Animacao;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Random;

public class Inimigo extends Entidade {
    public final TipoMonstro tipo;
    private final Random rnd;
    private float yaw;
    private final Vector3f destino = new Vector3f();
    private float tempoDestino, recarga, tempoAtaque, tempoDor;
    private int tirosRestantes;
    private float proximoTiro;
    private boolean railDisparado, enxerga;
    private float tempoVisao;
    private final Vector3f alvoRail = new Vector3f();

    private Animacao anim;
    private float tempoAnim;
    private final int[] q = new int[2];
    private final Matrix4f matriz = new Matrix4f();
    private final Vector3f frente = new Vector3f();

    public Inimigo(TipoMonstro tipo, Vector3f pes, Random rnd) {
        this.tipo = tipo;
        this.rnd = rnd;
        pos.set(pes).add(0, tipo.centro(), 0);
        destino.set(pos);
        yaw = rnd.nextFloat() * 6.283f;
        recarga = 2 + rnd.nextFloat() * 2;
        anim = tipo.parado();
        tempoAnim = rnd.nextFloat() * 3;
        raio = tipo.raio();
        vida = tipo.vida();
    }

    @Override
    public void atualizar(float dt, Jogo jogo) {
        Jogador j = jogo.jogador;
        float dx = j.pos.x - pos.x, dz = j.pos.z - pos.z;
        float dist = (float) Math.sqrt(dx * dx + dz * dz);
        // só "vê" o jogador com linha de visão livre (testada a cada 0.3 s: é uma marcha pelo cenário)
        tempoVisao -= dt;
        if (tempoVisao <= 0) {
            tempoVisao = 0.3f;
            enxerga = j.vivo && dist < Config.VISAO_INIMIGO
                    && jogo.cenario.visivel(new Vector3f(pos).add(0, 0.8f, 0), j.pos);
        }
        boolean viu = j.vivo && dist < Config.VISAO_INIMIGO && enxerga;

        tempoDestino -= dt;
        float alvoX, alvoZ;
        if (viu) {
            alvoX = j.pos.x;
            alvoZ = j.pos.z;
        } else {
            if (tempoDestino <= 0 || Math.hypot(destino.x - pos.x, destino.z - pos.z) < 3) novoDestino();
            alvoX = destino.x;
            alvoZ = destino.z;
        }
        float ax = alvoX - pos.x, az = alvoZ - pos.z;
        float distAlvo = (float) Math.sqrt(ax * ax + az * az);

        // --- vira suavemente para o alvo (yaw = 0 olha para -Z)
        if (distAlvo > 0.5f) {
            float desejado = (float) Math.atan2(-ax, -az);
            float diff = (float) Math.IEEEremainder(desejado - yaw, Math.PI * 2);
            yaw += diff * Math.min(1, dt * 5);
        }
        frente.set(-(float) Math.sin(yaw), 0, -(float) Math.cos(yaw));

        // --- anda (não chega perto demais do jogador; para enquanto ataca ou sente dor)
        tempoAtaque -= dt;
        tempoDor -= dt;
        boolean andando = tempoAtaque <= 0 && tempoDor <= 0 && distAlvo > (viu ? 22 : 1);
        if (andando) {
            float passo = tipo.velocidade() * (viu ? 1.4f : 0.8f) * dt / distAlvo;
            float nx = pos.x + ax * passo, nz = pos.z + az * passo;
            if (podePisar(jogo, nx, nz)) {
                pos.x = nx;
                pos.z = nz;
            } else if (podePisar(jogo, nx, pos.z)) {
                pos.x = nx; // desliza ao longo da parede
            } else if (podePisar(jogo, pos.x, nz)) {
                pos.z = nz;
            } else {
                novoDestino();
                andando = false;
            }
        }
        // empurra para longe dos outros bots (não ficarem um dentro do outro)
        for (Inimigo o : jogo.inimigos) {
            if (o == this) continue;
            float ox = pos.x - o.pos.x, oz = pos.z - o.pos.z, d2 = ox * ox + oz * oz;
            float min = raio + o.raio;
            if (d2 > 0.01f && d2 < min * min) {
                float d = (float) Math.sqrt(d2), k = (min - d) * 0.5f / d;
                if (podePisar(jogo, pos.x + ox * k, pos.z + oz * k)) {
                    pos.x += ox * k;
                    pos.z += oz * k;
                }
            }
        }
        float pes = pos.y - tipo.centro();
        float chao = jogo.cenario.chao(pos.x, pes + Config.DEGRAU, pos.z);
        if (chao > -1e8f) pos.y = chao + tipo.centro();

        recarga -= dt;
        if (viu && dist < Config.ALCANCE_TIRO_INIMIGO && recarga <= 0 && tempoDor <= 0 && tempoAtaque <= 0) {
            recarga = tipo.recargaMin() + rnd.nextFloat() * (tipo.recargaMax() - tipo.recargaMin());
            tempoAtaque = tipo.ataque().duracao();
            trocarAnim(tipo.ataque());
            tirosRestantes = tipo.tirosPorAtaque();
            proximoTiro = tempoAtaque * 0.3f;
            railDisparado = false;
            alvoRail.set(j.pos);
        }
        if (tempoAtaque > 0 && j.vivo) {
            float decorrido = tipo.ataque().duracao() - tempoAtaque;
            if (tipo.tipoAtaque() == TipoMonstro.Ataque.RAJADA) {
                if (tirosRestantes > 0 && decorrido >= proximoTiro) {
                    tirosRestantes--;
                    proximoTiro += 0.12f;
                    atirarBala(jogo, j);
                }
            } else if (!railDisparado && decorrido >= tipo.ataque().duracao() * 0.55f) {
                railDisparado = true;
                Vector3f origem = bocaDoMonstro();
                Vector3f dir = new Vector3f(alvoRail).sub(origem).normalize();
                Vector3f fim = jogo.fimDoRaio(origem, dir, 250);
                if (j.colideSegmento(origem, fim, 0.2f)) j.levarDano(tipo.dano(), jogo);
                jogo.criarRaio(origem, fim, 1f, 0.35f, 0.25f);
            }
        }

        if (tempoAtaque <= 0 && tempoDor <= 0) trocarAnim(andando ? tipo.correr() : tipo.parado());
        tempoAnim += dt;
        if (piscar > 0) piscar -= dt;
    }

    private Vector3f bocaDoMonstro() {
        return new Vector3f(pos).fma(1.2f, frente).add(0, 0.5f, 0);
    }

    private void atirarBala(Jogo jogo, Jogador j) {
        Vector3f origem = bocaDoMonstro();
        float t = origem.distance(j.pos) / Config.VEL_TIRO_INIMIGO;
        Vector3f mira = new Vector3f(j.pos).fma(t, j.vel);
        mira.add((rnd.nextFloat() - 0.5f) * 4, (rnd.nextFloat() - 0.5f) * 3, (rnd.nextFloat() - 0.5f) * 4);
        Vector3f v = mira.sub(origem).normalize().mul(Config.VEL_TIRO_INIMIGO);
        jogo.disparar(new Projetil(Projetil.Tipo.BALA, origem, v, false, tipo.dano()));
        jogo.clarao(origem, 0.9f);
    }

    private boolean podePisar(Jogo jogo, float x, float z) {
        return jogo.cenario.livre(x, pos.y - tipo.centro(), z, Config.RAIO_PAREDE, Config.ALTURA_MONSTRO);
    }

    private void novoDestino() {
        float a = rnd.nextFloat() * 6.283f, r = 15 + rnd.nextFloat() * 45;
        destino.set(pos.x + (float) Math.cos(a) * r, 0, pos.z + (float) Math.sin(a) * r);
        tempoDestino = 4 + rnd.nextFloat() * 5;
    }

    private void trocarAnim(Animacao a) {
        if (anim != a) { anim = a; tempoAnim = 0; }
    }

    @Override
    public void levarDano(float dano, Jogo jogo) {
        super.levarDano(dano, jogo);
        if (vivo && tempoAtaque <= 0 && tempoDor <= 0 && rnd.nextFloat() < 0.3f) {
            tempoDor = tipo.dor().duracao();
            trocarAnim(tipo.dor());
        }
    }

    @Override
    protected void aoMorrer(Jogo jogo) {
        jogo.criarCadaver(tipo.modelo(), tipo.morte(), pos, tipo.centro(), tipo.pe(), tipo.escala(), yaw, tipo.cor());
        jogo.pontuar(tipo.pontos());
    }

    @Override
    public void desenhar(Jogo jogo) {
        matriz.translation(pos.x, pos.y - tipo.centro() + tipo.pe(), pos.z).rotateY(yaw).scale(tipo.escala());
        float t = anim.quadro(tempoAnim, q);
        float[] c = tipo.cor();
        jogo.desenharMD2(tipo.modelo(), matriz, q[0], q[1], t, c[0], c[1], c[2], piscar > 0 ? 0.7f : 0);
    }
}

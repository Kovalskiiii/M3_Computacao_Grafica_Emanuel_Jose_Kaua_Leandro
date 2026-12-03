package jogo.mundo;

import jogo.Config;
import jogo.engine.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.File;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.GL_MULTISAMPLE;

public class Jogo {
    public enum Estado { JOGANDO, MORTO, PAUSADO, FIM }

    public final Janela janela;
    public final Entrada entrada;
    public final Camera camera = new Camera();
    private final Random rnd = new Random();

    public Cenario cenario;
    private final String nomeMapa;
    public ModeloMD2 modeloBixo, modeloFoguete, modeloCd;
    public int verticeMaoDireita;
    public final List<Arma> armas = new ArrayList<>();
    private final List<TipoMonstro> monstros = new ArrayList<>();
    private final List<Item.Tipo> tiposItem = new ArrayList<>();
    public Malha malhaQuad;
    public Textura texTiro, texFumaca;
    private Textura[] sprExplosao, sprExplosaoFogo, sprFaisca, sprClarao;
    private Textura[] digitos, digitosVermelhos;
    private Textura iconeVida, fonte;
    private Shader shMd2, shBillboard;
    private Hud hud;
    private final Matrix4f projArma = new Matrix4f();

    public final Jogador jogador = new Jogador();
    public final List<Inimigo> inimigos = new ArrayList<>();
    public final List<Item> itens = new ArrayList<>();
    private final List<Projetil> projeteis = new ArrayList<>();
    private final List<Projetil> novosProjeteis = new ArrayList<>();
    private final List<Explosao> explosoes = new ArrayList<>();
    private final List<Raio> raios = new ArrayList<>();
    private final List<Cadaver> cadaveres = new ArrayList<>();
    private final List<float[]> itensPendentes = new ArrayList<>(); // tempo até reaparecer

    public Estado estado = Estado.JOGANDO;
    private int pontos, vidas, onda;
    private float tempoMorto, tempo, flashDano, tempoTitulo;
    private boolean primeiraPessoa = false;
    private float distCamera = Config.DIST_CAMERA;
    private int quadros, fps;
    private float ultimaVida = 100;
    private Item.Tipo jetpack;
    private Item.Tipo avisoItem;          // último item pego (aviso no HUD)
    private float tempoAviso;
    /** Bots que a onda atual começou (para o "restantes / total") e brilho do botão de próxima onda. */
    private int totalOnda;
    private float brilhoBotao;

    private final Vector3f luzDir = new Vector3f(-0.4f, 0.8f, -0.35f).normalize();
    private final Matrix4f identidade = new Matrix4f();
    private final int[] q = new int[2];

    /** mapa = nome de um mapa do Quake 2 em assets/mapas, ou null para o terreno SRTM. */
    public Jogo(Janela janela, String mapa) {
        this.janela = janela;
        this.nomeMapa = mapa;
        this.entrada = new Entrada(janela);
        carregar();
        entrada.prenderMouse(true);
        novoJogo();
    }

    private void carregar() {
        shMd2 = new Shader("md2.vert", "modelo.frag");
        shBillboard = new Shader("billboard.vert", "billboard.frag");
        hud = new Hud();

        texTiro = new Textura("assets/texturas/tiro.png", false);
        texFumaca = new Textura("assets/texturas/explosao.png", false);

        sprExplosao = sprites("s_explo3_", 8);
        sprExplosaoFogo = sprites("s_explo2_", 13);
        sprFaisca = sprites("s_explod_", 6);
        sprClarao = sprites("s_flash_", 3);

        // HUD: números e ícones do Quake 2 (pixel art: filtro nearest)
        digitos = new Textura[10];
        digitosVermelhos = new Textura[10];
        for (int i = 0; i < 10; i++) {
            digitos[i] = pic("num_" + i);
            digitosVermelhos[i] = pic("anum_" + i);
        }
        iconeVida = pic("i_health");
        fonte = pic("conchars");

        modeloBixo = ModeloMD2.carregarMd2("assets/modelos/bixo-quake-tris.md2",
                new Textura("assets/modelos/bixo-quake.png", false));
        // ponta do braço direito do bixo (x > 0 é a direita do modelo), no quadro "parado"
        verticeMaoDireita = modeloBixo.verticeMaisAFrente(Config.BIXO_PARADO.inicio(), 5, 35, 5);
        modeloFoguete = md2("foguete");
        modeloCd = md2("cd");

        carregarArmas();
        carregarMonstros();
        carregarItens();

        malhaQuad = Malha.quad();
        cenario = nomeMapa == null
                ? new Terreno(Config.ARQUIVO_TERRENO, Config.TERRENO_REDUCAO, Config.TERRENO_CELULA, Config.TERRENO_ESCALA_ALTURA)
                : new Mapa(nomeMapa);

        glEnable(GL_DEPTH_TEST);
        glEnable(GL_MULTISAMPLE);
        float[] ceu = cenario.corCeu();
        glClearColor(ceu[0], ceu[1], ceu[2], 1);
    }

    /** Hotbar: as faixas de quadros vêm dos nomes dos quadros do MD2 (active / pow / idle). */
    private void carregarArmas() {
        ModeloMD2 espingarda = ModeloMD2.carregarMd2("assets/modelos/tris.md2",
                new Textura("assets/modelos/skin.png", false));
        armas.add(new Arma("Espingarda", espingarda, pic("w_shotgun"),
                new Animacao(0, 7, 16, false), new Animacao(8, 18, 16, false), new Animacao(19, 36, 8, true),
                Arma.Disparo.CHUMBO, 0.75f, 6, 9, 0.05f, false));
        armas.add(new Arma("Metralhadora", md2("armas/v_machn"), pic("w_machinegun"),
                new Animacao(0, 3, 16, false), new Animacao(4, 5, 22, false), new Animacao(6, 45, 8, true),
                Arma.Disparo.BALA, 0.09f, 7, 1, 0.025f, true));
        armas.add(new Arma("Lança-foguetes", md2("armas/v_rocket"), pic("w_rlauncher"),
                new Animacao(0, 4, 16, false), new Animacao(5, 12, 14, false), new Animacao(13, 50, 8, true),
                Arma.Disparo.FOGUETE, 0.9f, 90, 1, 0, false));
        armas.add(new Arma("Railgun", md2("armas/v_rail"), pic("w_railgun"),
                new Animacao(0, 3, 16, false), new Animacao(4, 18, 12, false), new Animacao(19, 56, 8, true),
                Arma.Disparo.RAIL, 1.4f, 100, 1, 0, false));
        armas.add(new Arma("Lança-CD", md2("armas/v_disint"), pic("k_datacd"),
                new Animacao(0, 8, 18, false), new Animacao(9, 23, 30, false), new Animacao(24, 46, 8, true),
                Arma.Disparo.CD, 0.45f, 40, 1, 0, false));
    }

    private void carregarMonstros() {
        float e = Config.ESCALA_MONSTRO;
        monstros.add(new TipoMonstro("Infantry", md2("monstros/infantry"), e,
                new Animacao(1, 22, 10, true), new Animacao(92, 99, 10, true), new Animacao(184, 198, 15, false),
                new Animacao(100, 109, 15, false), new Animacao(125, 144, 12, false),
                60, 7, TipoMonstro.Ataque.RAJADA, 5, 3, 2f, 3.5f, 100, new float[]{1, 1, 1}));
        monstros.add(new TipoMonstro("Gunner", md2("monstros/gunner"), e,
                new Animacao(0, 29, 10, true), new Animacao(94, 101, 10, true), new Animacao(129, 150, 15, false),
                new Animacao(185, 189, 12, false), new Animacao(190, 200, 10, false),
                90, 6, TipoMonstro.Ataque.RAJADA, 7, 4, 2.5f, 4f, 150, new float[]{1, 1, 1}));
        monstros.add(new TipoMonstro("Gladiator", md2("monstros/gladiatr"), e * 1.1f,
                new Animacao(0, 6, 7, true), new Animacao(23, 28, 10, true), new Animacao(46, 54, 8, false),
                new Animacao(55, 60, 12, false), new Animacao(61, 82, 12, false),
                160, 5, TipoMonstro.Ataque.RAIL, 1, 30, 3f, 5f, 250, new float[]{1, 1, 1}));
    }

    private void carregarItens() {
        tiposItem.add(new Item.Tipo("Stimpack", md2("itens/stimpack"), pic("i_health"), 10, 100, 0.1f, 0.38f));
        tiposItem.add(new Item.Tipo("Kit médio", md2("itens/medium"), pic("i_health"), 25, 100, 0.1f, 0.27f));
        tiposItem.add(new Item.Tipo("Kit grande", md2("itens/large"), pic("i_health"), 50, 100, 0.1f, 0.16f));
        tiposItem.add(new Item.Tipo("Mega-vida", md2("itens/mega_h"), pic("p_megahealth"), 100, 200, 0.08f, 0.06f));
        jetpack = new Item.Tipo("Jetpack", md2("itens/pack"), pic("i_pack"), 0, 0, 0.07f, 0.13f, Config.JETPACK_COMBUSTIVEL);
        tiposItem.add(jetpack);
    }

    private static ModeloMD2 md2(String pasta) {
        String base = "assets/modelos/" + pasta + "/";
        return ModeloMD2.carregarMd2(base + "tris.md2", new Textura(base + "skin.png", false));
    }

    private static Textura pic(String nome) {
        return new Textura("assets/pics/" + nome + ".png", false, true);
    }

    private static Textura[] sprites(String prefixo, int n) {
        Textura[] t = new Textura[n];
        for (int i = 0; i < n; i++) t[i] = new Textura("assets/sprites/" + prefixo + i + ".png", false);
        return t;
    }

    public void novoJogo() {
        pontos = 0;
        vidas = Config.VIDAS;
        onda = 0;
        projeteis.clear();
        explosoes.clear();
        raios.clear();
        cadaveres.clear();
        itens.clear();
        itensPendentes.clear();
        for (int i = 0; i < Config.ITENS; i++) criarItem();
        jogador.armaAtual = 0;
        renascerJogador();
        novaOnda();
        estado = Estado.JOGANDO;
    }

    private void novaOnda() {
        onda++;
        inimigos.clear();
        int n = Config.INIMIGOS_ONDA_1 + onda - 1;
        for (int i = 0; i < n; i++) {
            // o gladiator (railgun) só aparece a partir da onda 2
            int tipos = onda >= 2 ? monstros.size() : monstros.size() - 1;
            TipoMonstro t = monstros.get(rnd.nextInt(tipos));
            inimigos.add(new Inimigo(t, cenario.pontoInimigo(jogador.pos, rnd), rnd));
        }
        totalOnda = n;
        System.out.println("Onda " + onda + ": " + n + " bots");
    }

    private void criarItem() {
        float sorteio = rnd.nextFloat(), soma = 0;
        Item.Tipo tipo = tiposItem.get(0);
        for (Item.Tipo t : tiposItem) {
            soma += t.chance();
            if (sorteio <= soma) { tipo = t; break; }
        }
        // evita dois itens no mesmo lugar (no mapa os pontos são fixos)
        Vector3f p = cenario.pontoItem(rnd);
        for (int k = 0; k < 10 && pertoDeItem(p); k++) p = cenario.pontoItem(rnd);
        p.y += Config.ITEM_ALTURA;
        itens.add(new Item(tipo, p));
    }

    private Textura iconeJetpack() { return jetpack.icone(); }

    private boolean pertoDeItem(Vector3f p) {
        for (Item i : itens) if (Math.abs(i.pos.x - p.x) < 1.5f && Math.abs(i.pos.z - p.z) < 1.5f) return true;
        return false;
    }

    private void renascerJogador() {
        float[] f = Config.SPAWN_FIXO;
        if (f != null) {
            Vector3f pes = new Vector3f(f[0], cenario.chao(f[0], f[1] + Config.DEGRAU, f[2]), f[2]);
            jogador.renascer(pes, (float) Math.toRadians(f[3]), this);
        } else {
            Cenario.Ponto p = cenario.inicioJogador(rnd);
            jogador.renascer(p.pes(), p.yaw(), this);
        }
        jogador.atualizarMatrizes(this);
        ultimaVida = jogador.vida;
    }

    public void disparar(Projetil p) { novosProjeteis.add(p); }
    public void pontuar(int p) { pontos += p; }
    public boolean cameraPrimeiraPessoa() { return primeiraPessoa && jogador.vivo; }

    public void criarCadaver(ModeloMD2 m, Animacao morte, Vector3f centro, float alturaCentro, float pe,
                             float escala, float yaw, float[] cor) {
        cadaveres.add(new Cadaver(m, morte, centro, alturaCentro, pe, escala, yaw, cor));
        explodir(new Vector3f(centro), 3f);
    }

    public void criarRaio(Vector3f a, Vector3f b, float r, float g, float bl) { raios.add(new Raio(a, b, r, g, bl)); }

    public void explodir(Vector3f onde, float tamanho) {
        explosoes.add(new Explosao(sprExplosao, onde, tamanho, 0.6f, rnd.nextFloat() * 6.28f, 0, 1, 1, 1));
    }

    public void faisca(Vector3f onde) {
        explosoes.add(new Explosao(sprFaisca, onde, 1.3f, 0.3f, rnd.nextFloat() * 6.28f, 0, 1, 1, 1));
    }

    public void clarao(Vector3f onde, float tamanho) {
        explosoes.add(new Explosao(sprClarao, onde, tamanho, 0.1f, rnd.nextFloat() * 6.28f, 0, 1, 1, 1));
    }

    public void fumaca(Vector3f onde) {
        explosoes.add(new Explosao(new Textura[]{texFumaca}, onde, 0.9f, 0.7f, rnd.nextFloat() * 6.28f, 1.5f, 0.45f, 0.45f, 0.45f));
    }

    /** Explosão do foguete: dano que diminui com a distância (o jogador também se machuca, pela metade). */
    public void explosaoEmArea(Vector3f centro, float raio, float dano, boolean doJogador) {
        explosoes.add(new Explosao(sprExplosaoFogo, centro, raio * 0.9f, 0.7f, 0, 0, 1, 1, 1));
        explodir(centro, raio * 0.7f);
        for (Inimigo e : inimigos) {
            float d = e.pos.distance(centro);
            if (doJogador && e.vivo && d < raio + e.raio) e.levarDano(dano * (1 - Math.max(0, d - e.raio) / raio), this);
        }
        float d = jogador.pos.distance(centro);
        if (jogador.vivo && d < raio + jogador.raio) {
            float fator = doJogador ? 0.5f : 1f;
            jogador.levarDano(dano * fator * (1 - Math.max(0, d - jogador.raio) / raio), this);
        }
    }

    public void itemPego(Item item) {
        avisoItem = item.tipo;
        tempoAviso = 1.6f;
        itensPendentes.add(new float[]{Config.ITEM_REAPARECER});
        clarao(item.pos, 3f);
    }

    public void jogadorMorreu() {
        vidas--;
        tempoMorto = 0;
        estado = vidas > 0 ? Estado.MORTO : Estado.FIM;
    }

    /** Direção do centro da tela (a mira) em coordenadas de mundo. */
    private Vector3f direcaoCamera() {
        return new Vector3f(camera.alvo).sub(camera.posicao).normalize();
    }

    /** Onde um raio saindo de "origem" na direção "dir" bate no cenário (ou o ponto a "max" de distância). */
    public Vector3f fimDoRaio(Vector3f origem, Vector3f dir, float max) {
        Vector3f fim = new Vector3f(origem).fma(max, dir);
        Vector3f bateu = cenario.colisaoSegmento(origem, fim);
        return bateu != null ? bateu : fim;
    }

    /**
     * Ponto do mundo que está no centro da tela: raio saindo da câmera contra o cenário
     * (marcha em passos) e contra as esferas dos inimigos. Os tiros saem da boca da arma em
     * direção a esse ponto, assim acertam o que a mira mostra mesmo em terceira pessoa.
     */
    public Vector3f pontoMirado() {
        Vector3f o = camera.posicao, d = direcaoCamera();
        float tMin = cameraPrimeiraPessoa() ? 0.5f : distCamera; // não mira no que está entre a câmera e o bixo
        float tMax = fimDoRaio(new Vector3f(o).fma(tMin, d), d, 400).distance(o);
        for (Inimigo e : inimigos) {
            // raio x esfera: |o + t d - c|² = r²
            float cx = o.x - e.pos.x, cy = o.y - e.pos.y, cz = o.z - e.pos.z;
            float b = cx * d.x + cy * d.y + cz * d.z;
            float c = cx * cx + cy * cy + cz * cz - e.raio * e.raio;
            float disc = b * b - c;
            if (disc < 0) continue;
            float t = -b - (float) Math.sqrt(disc);
            if (t > tMin && t < tMax) tMax = t;
        }
        return new Vector3f(o).fma(tMax, d);
    }

    private Vector3f olhoPrimeiraPessoa() {
        Jogador j = jogador;
        return new Vector3f(j.pos.x, j.pes() + 3.6f, j.pos.z).fma(1.4f, j.frente);
    }

    public Vector3f bocaPrimeiraPessoa() {
        return olhoPrimeiraPessoa().fma(1.5f, jogador.mira).fma(0.35f, jogador.direita).fma(-0.35f, camera.cimaTela);
    }

    public void atualizar(float dt) {
        entrada.atualizar();
        quadros++;

        if (entrada.apertou(GLFW_KEY_ESCAPE)) janela.fechar();
        if (entrada.apertou(GLFW_KEY_C)) primeiraPessoa = !primeiraPessoa;
        if (entrada.apertou(GLFW_KEY_R)) novoJogo();
        if (entrada.apertou(GLFW_KEY_F12)) capturar(null);
        if (entrada.apertou(GLFW_KEY_F9)) { // imprime a posição atual no formato do Config.SPAWN_FIXO
            System.out.printf(java.util.Locale.ROOT, "SPAWN_FIXO = {%.1ff, %.1ff, %.1ff, %.0ff};%n",
                    jogador.pos.x, jogador.pes(), jogador.pos.z, Math.toDegrees(jogador.yaw));
        }
        if (entrada.apertou(GLFW_KEY_P) && (estado == Estado.JOGANDO || estado == Estado.PAUSADO)) {
            estado = estado == Estado.PAUSADO ? Estado.JOGANDO : Estado.PAUSADO;
            entrada.prenderMouse(estado != Estado.PAUSADO);
        }
        if (estado == Estado.FIM && entrada.apertou(GLFW_KEY_ENTER)) novoJogo();
        // botão "próxima onda": pula a onda atual (os bots restantes somem, sem o bônus de limpar)
        if (entrada.apertou(GLFW_KEY_N) && estado == Estado.JOGANDO) {
            novaOnda();
            brilhoBotao = 1;
        }
        brilhoBotao = Math.max(0, brilhoBotao - dt * 2);

        atualizarTitulo(dt);
        if (estado == Estado.PAUSADO) return;
        tempo += dt;

        // vida acima de 100 (mega-vida) vai baixando devagar
        if (jogador.vivo && jogador.vida > 100) jogador.vida = Math.max(100, jogador.vida - dt * 2);
        ultimaVida = jogador.vida;
        jogador.atualizar(dt, this);
        flashDano = Math.max(0, flashDano - dt * 2.5f);
        tempoAviso -= dt;

        atualizarLista(inimigos, dt);
        atualizarLista(itens, dt);
        atualizarLista(projeteis, dt);
        atualizarLista(explosoes, dt);
        atualizarLista(raios, dt);
        atualizarLista(cadaveres, dt);
        projeteis.addAll(novosProjeteis);
        novosProjeteis.clear();
        if (jogador.vida < ultimaVida) flashDano = 1; // levou dano neste quadro: tela avermelha

        if (inimigos.isEmpty() && estado == Estado.JOGANDO) {
            pontuar(250 * onda);
            novaOnda();
        }
        for (Iterator<float[]> it = itensPendentes.iterator(); it.hasNext(); ) {
            float[] t = it.next();
            t[0] -= dt;
            if (t[0] <= 0) {
                it.remove();
                criarItem();
            }
        }

        if (estado == Estado.MORTO) {
            tempoMorto += dt;
            if (tempoMorto > 3) {
                renascerJogador();
                estado = Estado.JOGANDO;
            }
        }
        atualizarCamera(dt);
    }

    private <T extends Entidade> void atualizarLista(List<T> lista, float dt) {
        for (Iterator<T> it = lista.iterator(); it.hasNext(); ) {
            T e = it.next();
            if (e.vivo) e.atualizar(dt, this);
            if (!e.vivo) it.remove();
        }
    }

    private void atualizarCamera(float dt) {
        Jogador j = jogador;
        Vector3f cimaMundo = new Vector3f(0, 1, 0);
        if (!j.vivo) {
            // orbita lentamente o local da morte
            float a = tempo * 0.4f;
            Vector3f desejada = new Vector3f(j.pos).add((float) Math.cos(a) * 16, 8, (float) Math.sin(a) * 16);
            camera.seguir(desejada, j.pos, cimaMundo, 2f, dt);
        } else if (primeiraPessoa) {
            Vector3f olho = olhoPrimeiraPessoa();
            camera.posicao.set(olho);
            camera.alvo.set(olho).fma(50, j.mira);
            camera.cima.set(cimaMundo);
            camera.atualizar();
        } else {
            // terceira pessoa "por cima do ombro": gira em volta do bixo com a mira.
            // Os segmentos corpo -> ombro -> câmera são testados contra o cenário para a câmera
            // não atravessar paredes (no mapa) nem entrar no morro (no terreno).
            Vector3f corpo = new Vector3f(j.pos).add(0, 2.0f, 0);
            Vector3f pivo = limitar(corpo, new Vector3f(corpo).fma(Config.OMBRO_CAMERA, j.direita));
            Vector3f desejada = new Vector3f(pivo).fma(-Config.DIST_CAMERA, j.mira).add(0, 1.5f, 0);
            camera.posicao.set(limitar(pivo, desejada));
            camera.alvo.set(pivo).fma(40, j.mira);
            camera.cima.set(cimaMundo);
            camera.atualizar();
            distCamera = camera.posicao.distance(pivo);
        }
    }

    /** Ponto b, ou um pouco antes de onde o segmento a→b bate no cenário. */
    private Vector3f limitar(Vector3f a, Vector3f b) {
        Vector3f bateu = cenario.colisaoSegmento(a, b);
        if (bateu == null) return b;
        float d = Math.max(0, bateu.distance(a) - 0.5f);
        return new Vector3f(b).sub(a).normalize().mul(d).add(a);
    }

    private void atualizarTitulo(float dt) {
        tempoTitulo += dt;
        if (tempoTitulo < 0.25f) return;
        fps = Math.round(quadros / tempoTitulo);
        quadros = 0;
        tempoTitulo = 0;
        String extra = switch (estado) {
            case PAUSADO -> "  ||  PAUSADO (P)";
            case MORTO -> "  ||  MORREU! renascendo...";
            case FIM -> "  ||  FIM DE JOGO - Enter para recomeçar";
            default -> cenario.dentroDaArea(jogador.pos.x, jogador.pos.z) ? "" : "  ||  FORA DA ÁREA! VOLTE";
        };
        janela.setTitulo(String.format("%s  |  %s  |  Pontos %d  |  Vidas %d  |  Onda %d (%d bots)  |  %d FPS%s",
                Config.TITULO, jogador.arma(this).nome, pontos, vidas, onda, inimigos.size(), fps, extra));
    }

    public void redimensionar() {
        glViewport(0, 0, janela.largura(), janela.altura());
        camera.perspectiva(Config.FOV_GRAUS, janela.aspecto(), Config.Z_NEAR, Config.Z_FAR);
        // a arma em primeira pessoa usa unidades do Quake e uma projeção própria
        projArma.setPerspective((float) Math.toRadians(Config.FOV_ARMA_GRAUS), janela.aspecto(), 0.5f, 500f);
    }

    public void desenhar() {
        if (janela.consumirRedimensionamento()) redimensionar();
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

        // filtros de cor: vermelho ao levar dano, preto e branco ao morrer/pausar
        float cinza = switch (estado) {
            case MORTO, FIM -> 1f;
            case PAUSADO -> 0.7f;
            default -> 0f;
        };
        float f = flashDano * 0.6f;

        filtro[0] = 1; filtro[1] = 1 - f; filtro[2] = 1 - f; filtro[3] = cinza;

        // 1) céu e cenário (terreno ou mapa do Quake 2)
        cenario.desenharCeu(this);
        cenario.desenharOpaco(this);

        // 2) modelos animados (MD2): bixo, bots, itens de cura, foguetes
        prepararShader(shMd2);
        for (Item i : itens) i.desenhar(this);
        for (Cadaver c : cadaveres) c.desenhar(this);
        for (Inimigo i : inimigos) i.desenhar(this);
        for (Projetil p : projeteis) p.desenharModelo(this);
        jogador.desenhar(this);

        // 3) superfícies semitransparentes do cenário (água do terreno, vidro/água do mapa)
        cenario.desenharTransparente(this);

        glEnable(GL_BLEND);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
        // 4) billboards sem escrever no depth buffer:
        //    sprites do Quake (explosões, fumaça) com mistura normal; tiros e raios com mistura aditiva (brilham)
        glDepthMask(false);
        prepararShader(shBillboard);
        shBillboard.set("uCamDireita", camera.direita);
        shBillboard.set("uCamCima", camera.cimaTela);
        for (Explosao e : explosoes) e.desenhar(this);
        glBlendFunc(GL_SRC_ALPHA, GL_ONE);
        for (Projetil p : projeteis) p.desenhar(this);
        for (Raio r : raios) r.desenhar(this);
        if (jogador.voando) { // chama do jetpack
            Vector3f bocal = jogador.bocalJato(new Vector3f());
            float pisca = 0.8f + 0.4f * rnd.nextFloat();
            desenharBillboard(texTiro, bocal, 1.6f * pisca, tempo * 9, 1f, 0.55f, 0.15f, 1f);
            desenharBillboard(texTiro, bocal.add(0, -0.7f, 0), 1.0f * pisca, -tempo * 7, 1f, 0.8f, 0.3f, 0.8f);
        }
        glDepthMask(true);
        glDisable(GL_BLEND);

        // 5) arma em primeira pessoa: limpa o depth para ela nunca entrar na parede
        if (cameraPrimeiraPessoa()) desenharArmaPrimeiraPessoa();

        // 6) HUD 2D
        desenharHud();
    }

    private void desenharArmaPrimeiraPessoa() {
        glClear(GL_DEPTH_BUFFER_BIT);
        prepararShader(shMd2);
        shMd2.set("uView", identidade);
        shMd2.set("uProj", projArma);
        shMd2.set("uCamPos", 0, 0, 0);
        shMd2.set("uLuzDir", camera.view.transformDirection(new Vector3f(luzDir)).normalize());
        // balanço ao andar
        float bob = jogador.andando ? (float) Math.sin(tempo * 9) : 0;
        Matrix4f m = new Matrix4f().translation(bob * 0.4f, -1 - Math.abs(bob) * 0.5f, -2);
        float t = jogador.animArma.quadro(jogador.tempoArma, q);
        desenharMD2(jogador.arma(this).modelo, m, q[0], q[1], t, 1, 1, 1, jogador.piscar > 0 ? 0.5f : 0);
    }

    private void desenharHud() {
        int W = janela.largura(), H = janela.altura();
        float u = Math.max(0.75f, H / 900f); // escala da interface conforme a altura da janela
        hud.comecar(W, H);

        if (jogador.vivo && estado == Estado.JOGANDO) {
            float cx = W / 2f, cy = H / 2f, l = 9 * u, e = 2 * u, g = 4 * u;
            hud.retangulo(cx - g - l, cy - e / 2, l, e, 1, 1, 1, 0.85f);
            hud.retangulo(cx + g, cy - e / 2, l, e, 1, 1, 1, 0.85f);
            hud.retangulo(cx - e / 2, cy - g - l, e, l, 1, 1, 1, 0.85f);
            hud.retangulo(cx - e / 2, cy + g, e, l, 1, 1, 1, 0.85f);
        }

        int n = armas.size();
        float slot = 64 * u, esp = 8 * u, total = n * slot + (n - 1) * esp;
        float hx = (W - total) / 2f, hy = H - slot - 20 * u;

        // barra de vida (sobe se a janela for estreita e bater na hotbar)
        float vida = Math.max(0, jogador.vida);
        float ix = 24 * u, iy = H - 24 * u - 48 * u;
        if (ix + 380 * u > hx - 8 * u) iy = hy - 80 * u;
        hud.retangulo(ix - 6 * u, iy - 6 * u, 380 * u, 60 * u, 0, 0, 0, 0.45f);
        hud.imagem(iconeVida, ix, iy, 48 * u, 48 * u);
        float bx = ix + 58 * u, by = iy + 12 * u, bw = 220 * u, bh = 24 * u;
        hud.retangulo(bx, by, bw, bh, 0.15f, 0.02f, 0.02f, 0.9f);
        float k = Math.min(vida, 100) / 100f;
        float r = k < 0.5f ? 1 : 2 - 2 * k, gr = k < 0.5f ? 2 * k : 1; // vermelho -> amarelo -> verde
        boolean critico = vida < 25 && (int) (tempo * 4) % 2 == 0;
        hud.retangulo(bx, by, bw * k, bh, r, gr, 0.1f, critico ? 0.5f : 1);
        if (vida > 100) hud.retangulo(bx, by, bw * Math.min(1, (vida - 100) / 100f), bh * 0.35f, 0.3f, 0.8f, 1, 1);
        hud.moldura(bx, by, bw, bh, 2 * u, 0.9f, 0.9f, 0.9f, 0.9f);
        hud.numero(vida < 25 ? digitosVermelhos : digitos, Math.round(vida), bx + bw + 10 * u, iy + 4 * u, 40 * u, false, 1);

        // --- combustível do jetpack (só aparece quando há): ícone da mochila + barra laranja
        if (jogador.combustivel > 0) {
            float jy = iy - 50 * u;
            hud.retangulo(ix - 6 * u, jy - 4 * u, 300 * u, 44 * u, 0, 0, 0, 0.45f);
            hud.imagem(iconeJetpack(), ix, jy, 36 * u, 36 * u);
            float jbx = ix + 46 * u, jby = jy + 10 * u, jbw = 220 * u, jbh = 16 * u;
            hud.retangulo(jbx, jby, jbw, jbh, 0.15f, 0.08f, 0.02f, 0.9f);
            boolean pouco = jogador.combustivel < 2 && (int) (tempo * 4) % 2 == 0;
            hud.retangulo(jbx, jby, jbw * jogador.combustivel / Config.JETPACK_MAX, jbh, 1, 0.55f, 0.1f, pouco ? 0.5f : 1);
            hud.moldura(jbx, jby, jbw, jbh, 2 * u, 0.9f, 0.9f, 0.9f, 0.9f);
        }

        for (int i = 0; i < n; i++) {
            float x = hx + i * (slot + esp);
            boolean sel = i == jogador.armaAtual;
            hud.retangulo(x, hy, slot, slot, 0, 0, 0, sel ? 0.65f : 0.4f);
            float m = 8 * u;
            hud.imagem(armas.get(i).icone, x + m, hy + m, slot - 2 * m, slot - 2 * m, 1, 1, 1, sel ? 1 : 0.55f);
            if (sel) hud.moldura(x, hy, slot, slot, 3 * u, 1, 0.8f, 0.2f, 1);
            else hud.moldura(x, hy, slot, slot, 1.5f * u, 0.6f, 0.6f, 0.6f, 0.6f);
            hud.numero(digitosVermelhos, i + 1, x + 3 * u, hy + 3 * u, 18 * u, false, 0.9f);
        }

        // aviso do item pego
        if (tempoAviso > 0 && avisoItem != null) {
            float a = Math.min(1, tempoAviso * 2);
            float ax = W / 2f - 50 * u, ay = hy - 70 * u - (1.6f - tempoAviso) * 20 * u;
            hud.imagem(avisoItem.icone(), ax, ay, 40 * u, 40 * u, 1, 1, 1, a);
            hud.numero(digitos, avisoItem.valorAviso(), ax + 48 * u, ay + 4 * u, 32 * u, false, a);
        }

        float t = 22 * u;
        String txtOnda = "ONDA " + onda;
        hud.retangulo(16 * u, 14 * u, txtOnda.length() * t + 16 * u, t + 16 * u, 0, 0, 0, 0.45f);
        hud.textoSombra(fonte, txtOnda, 24 * u, 22 * u, t, 0, 1, 0.8f, 0.2f, 1);
        float fimOnda = 16 * u + txtOnda.length() * t + 16 * u;
        String rotulo = "[N] PROXIMA ONDA";
        float bt = 14 * u, bxx = 16 * u, byy = 14 * u + t + 24 * u, bww = rotulo.length() * bt + 16 * u, bhh = bt + 14 * u;
        float acesa = brilhoBotao;
        hud.retangulo(bxx, byy, bww, bhh, 0.25f + 0.5f * acesa, 0.12f + 0.3f * acesa, 0.05f, 0.75f);
        hud.moldura(bxx, byy, bww, bhh, 2 * u, 1, 0.8f, 0.2f, 0.6f + 0.4f * acesa);
        hud.textoSombra(fonte, rotulo, bxx + 8 * u, byy + 7 * u, bt, 0, 1, 1, 1, 1);

        int restantes = inimigos.size();
        String txt = "BOTS RESTANTES: " + restantes + "/" + totalOnda;
        float tc = 18 * u;
        float meia = txt.length() * tc / 2 + 10 * u;
        float cx = Math.max(W / 2f, fimOnda + 12 * u + meia); // janela estreita: não encosta no painel da onda
        hud.retangulo(cx - meia, 14 * u, 2 * meia, tc + 16 * u, 0, 0, 0, 0.45f);
        hud.textoSombra(fonte, txt, cx, 22 * u, tc, 0.5f, restantes <= 1 ? 1 : 0.9f, restantes <= 1 ? 0.4f : 0.9f, restantes <= 1 ? 0.3f : 0.9f, 1);

        hud.numero(digitos, pontos, W - 24 * u, 20 * u, 40 * u, true, 1);

        hud.terminar();
    }

    /** Filtros de cor do quadro atual: multiplicador RGB e quanto de preto e branco. */
    private final float[] filtro = {1, 1, 1, 0};

    public float tempo() { return tempo; }

    /** Uniforms comuns (câmera, luz, neblina, filtros de cor). */
    void prepararShader(Shader s) {
        float fr = filtro[0], fg = filtro[1], fb = filtro[2], cinza = filtro[3];
        float[] ceu = cenario.corCeu(), neb = cenario.neblina();
        s.usar();
        s.set("uView", camera.view);
        s.set("uProj", camera.projecao);
        s.set("uCamPos", camera.posicao);
        s.set("uLuzDir", luzDir);
        s.set("uCorCeu", ceu[0], ceu[1], ceu[2]);
        s.set("uNeblina", neb[0], neb[1], 0);
        s.set("uFiltro", fr, fg, fb);
        s.set("uCinza", cinza);
        s.set("uTex", 0);
    }

    /** Desenha um modelo MD2 misturando os quadros a e b (o shader md2 precisa estar ativo). */
    public void desenharMD2(ModeloMD2 m, Matrix4f model, int a, int b, float lerp, float r, float g, float bl, float brilho) {
        shMd2.set("uModel", model);
        shMd2.set("uLerp", lerp);
        shMd2.set("uCor", r, g, bl);
        shMd2.set("uBrilho", brilho);
        m.desenhar(a, b);
    }

    public void desenharBillboard(Textura t, Vector3f centro, float tamanho, float rot, float r, float g, float b, float a) {
        shBillboard.set("uCentro", centro);
        shBillboard.set("uTamanho", tamanho);
        shBillboard.set("uRot", rot);
        shBillboard.set("uCor", r, g, b, a);
        t.usar(0);
        malhaQuad.desenhar();
    }

    /** Salva a tela em capturas/. Deve ser chamado depois de desenhar() e antes de trocar buffers. */
    private String capturaPendente;

    public void capturar(String arquivo) {
        if (arquivo == null) {
            new File("capturas").mkdirs();
            arquivo = "capturas/captura_" + System.currentTimeMillis() + ".png";
        }
        capturaPendente = arquivo;
    }

    public void salvarCapturaPendente() {
        if (capturaPendente != null) {
            Captura.salvar(capturaPendente, janela.largura(), janela.altura());
            capturaPendente = null;
        }
    }
}

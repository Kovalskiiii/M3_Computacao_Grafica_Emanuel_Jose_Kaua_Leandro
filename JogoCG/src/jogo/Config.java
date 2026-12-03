package jogo;

import jogo.engine.Animacao;

public final class Config {
    private Config() {}

    // Janela
    public static final int LARGURA = 1600;
    public static final int ALTURA = 900;
    public static final String TITULO = "JogoCG";
    public static final boolean VSYNC = true;
    public static final int MSAA = 4;

    // Câmera / projeção
    public static final float FOV_GRAUS = 65f;
    public static final float FOV_ARMA_GRAUS = 90f;    // projeção própria da arma em primeira pessoa
    public static final float Z_NEAR = 0.3f;
    public static final float Z_FAR = 2000f;
    public static final float NEBLINA_INICIO = 250f;
    public static final float NEBLINA_FIM = 1100f;
    public static final float[] COR_CEU = {0.55f, 0.70f, 0.90f};
    public static final float DIST_CAMERA = 12f;      // terceira pessoa: distância atrás do bixo
    public static final float OMBRO_CAMERA = 2.2f;    // deslocamento lateral ("por cima do ombro")

    // Cenário: null = terreno SRTM, ou o nome de um mapa em assets/mapas (ex.: "base1")
    public static final String MAPA = null;
    public static final float ESCALA_MAPA = 0.06f;        // unidades do Quake -> mundo (igual aos modelos)

    // Corpo para colisão com paredes (no mapa) e degraus
    public static final float RAIO_PAREDE = 0.9f;
    public static final float ALTURA_CORPO = 3.8f;        // bixo
    public static final float ALTURA_MONSTRO = 3.4f;
    public static final float DEGRAU = 1.1f;              // 18 unidades do Quake: sobe escadas sem pular

    // Terreno (arquivo SRTM .hgt)
    public static final String ARQUIVO_TERRENO = "assets/terreno/S28W049.hgt";
    public static final int TERRENO_REDUCAO = 4;          // média de blocos 4x4 de amostras
    public static final float TERRENO_CELULA = 2.0f;      // unidades de mundo por célula
    public static final float TERRENO_ESCALA_ALTURA = 0.035f; // unidades por metro (exagerado)
    public static final float NIVEL_AGUA = 0.0f;
    public static final float AGUA_FUNDA = -1.2f;         // abaixo disso o bixo não entra

    // Bixo (unidades do Quake -> mundo)
    public static final float ESCALA_BIXO = 0.06f;
    public static final float BIXO_PE = 22f * ESCALA_BIXO; // os pés do modelo ficam em z = -22 (Quake)
    public static final float BIXO_CENTRO = 2.2f;           // dos pés até o centro do corpo (colisão)
    public static final float BIXO_RAIO = 2.0f;
    // Faixas de quadros do MD2 do bixo
    public static final Animacao BIXO_ATAQUE = new Animacao(0, 10, 16, false);
    public static final Animacao BIXO_MORTE = new Animacao(11, 30, 12, false);
    public static final Animacao BIXO_DOR = new Animacao(43, 47, 15, false);
    public static final Animacao BIXO_PARADO = new Animacao(48, 60, 8, true);
    public static final Animacao BIXO_ANDAR = new Animacao(61, 70, 10, true);

    // Armas
    public static final float ESCALA_ARMA = 0.13f;          // na mão do bixo (terceira pessoa)
    public static final float VEL_FOGUETE = 60f;
    public static final float RAIO_FOGUETE = 9f;            // dano em área da explosão

    // Jogador
    public static final float VEL_ANDAR = 9f, VEL_CORRER = 17f;
    public static final float GRAVIDADE = 38f, VEL_PULO = 15f;
    public static final float SENS_MOUSE = 0.0025f;       // rad por pixel
    public static final float GIRO_TECLADO = 2.2f;        // rad/s nas setas
    public static final float VEL_TIRO = 150f;
    public static final int VIDAS = 3;

    // Bots
    public static final float ESCALA_MONSTRO = 0.065f;
    public static final int INIMIGOS_ONDA_1 = 3;

    // Spawn fixo {x, y, z, yaw em graus}, ou null = ponto padrão do cenário (F9 imprime a posição atual)
    public static final float[] SPAWN_FIXO = null;

    // Jetpack
    public static final float JETPACK_COMBUSTIVEL = 8f;  // segundos de voo por item
    public static final float JETPACK_MAX = 16f;
    public static final float JETPACK_EMPUXO = 75f;      // aceleração para cima (a gravidade é 38)
    public static final float JETPACK_VEL_MAX = 12f;     // velocidade máxima de subida

    // Lança-CD
    public static final float VEL_CD = 55f;
    public static final int RICOCHETES_CD = 4;
    public static final float ESCALA_CD = 0.09f;
    public static final float VISAO_INIMIGO = 120f;
    public static final float ALCANCE_TIRO_INIMIGO = 80f;
    public static final float VEL_TIRO_INIMIGO = 60f;

    // Itens
    public static final int ITENS = 18;
    public static final float ITEM_ALTURA = 1.6f;         // acima do chão
    public static final float ITEM_REAPARECER = 8f;       // s até um item pego voltar em outro lugar
}

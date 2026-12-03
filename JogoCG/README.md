# JogoCG — bixo-quake sobre Florianópolis

Jogo 3D em Java + LWJGL 3 (OpenGL 3.3 core) que reúne, numa base única e limpa, o que foi
construído nos projetos da disciplina: modelos animados MD2 (interpolação de quadros-chave na GPU),
shaders GLSL, colisão, billboards, terreno real SRTM e filtros de cor.

Você controla o **bixo-quake** (o aracnídeo do Quake 2, `bixo-quake-tris.md2`) andando sobre o
relevo real da Grande Florianópolis (tile SRTM S28W049), com 5 armas na hotbar: espingarda,
metralhadora, lança-foguetes, railgun e lança-CD. Ondas de bots (monstros do Quake 2: infantry, gunner e
gladiator) caçam você; itens de cura espalhados pelo mapa recuperam a vida.

Em vez do terreno, dá para jogar dentro de um **mapa do Quake 2** (por exemplo
`./jogo.sh run --mapa base1`), com texturas, lightmaps, skybox e colisão com as paredes.

Como cada componente funciona por dentro (engine, entidades, colisão, shaders, ordem de desenho)
está explicado em [DOCUMENTACAO.md](DOCUMENTACAO.md).

## Rodando no Linux (Arch)

Requisitos: `jdk-openjdk` (21 ou mais novo) e `curl`. **Não precisa de Maven.**

```bash
./jogo.sh            # 1ª vez baixa as bibliotecas para lib/, compila e abre o jogo
./jogo.sh build      # só compila
./jogo.sh clean      # apaga out/
```

- Em sessão **Wayland** o jogo usa XWayland por padrão (tem borda de janela e é o caminho
  mais estável com driver NVIDIA). Para GLFW nativo Wayland: `JOGO_WAYLAND=1 ./jogo.sh`.
- Os shaders ficam em `assets/shaders/` e são lidos ao iniciar: dá para editar e rodar
  de novo sem recompilar o Java.
- Teste sem jogar: `./jogo.sh run --captura tela.png --quadros 300` salva a tela após
  300 quadros e fecha.
- Mapa do Quake 2 no lugar do terreno: `./jogo.sh run --mapa base1` (veja a seção *Mapas do Quake 2*).
- O `pom.xml` é opcional: serve para o VS Code/IntelliJ reconhecerem o projeto
  (ou `mvn compile exec:java`, se instalar o Maven).

## Rodando no Windows

O código Java é o mesmo. Só mudam as bibliotecas nativas do LWJGL (`natives-windows`) e o
script de build, que é o `jogo.bat`/`jogo.ps1` no lugar do `jogo.sh`.

1. **JDK 21 ou mais novo.** Por exemplo `winget install EclipseAdoptium.Temurin.21.JDK`, ou o
   instalador do site Adoptium com a opção "Set JAVA_HOME / add to PATH". Depois abra um
   terminal novo e confira com `java -version` e `javac -version`.
2. **Driver de vídeo atualizado** com OpenGL 3.3, o que qualquer placa NVIDIA, AMD ou Intel dos
   últimos ~12 anos tem. Máquina virtual sem aceleração 3D não roda.
3. Na pasta do projeto (no Prompt de Comando ou no PowerShell):
   ```bat
   jogo.bat                    :: baixa as bibliotecas para lib\ (1ª vez), compila e abre
   jogo.bat run --mapa base1   :: com argumentos
   jogo.bat build              :: só compila
   ```
   No PowerShell use `.\jogo.bat`. A internet só é necessária na primeira vez, para baixar os
   `.jar` do Maven Central.

Observações:
- Rode sempre pelo `jogo.bat`, ou a partir da pasta do projeto: o jogo lê `assets/` relativo ao
  diretório atual.
- Se copiar a pasta de um Linux, apague `lib/` e `out/` antes (ou deixe; o script só baixa o que
  falta, e os nativos de Linux e de Windows convivem na mesma `lib/`).
- Pela IDE (IntelliJ / VS Code com Java), o `pom.xml` escolhe os nativos do Windows sozinho.
  Rode a classe `jogo.Main` com o diretório de trabalho na raiz do projeto.
- `JOGO_WAYLAND` não tem efeito no Windows.

## Controles

| Tecla | Ação |
|---|---|
| W / A / S / D | anda (relativo para onde está olhando) |
| Shift | corre |
| Mouse (ou setas) | mira |
| Botão esquerdo, J ou Ctrl | atira |
| 1 a 5 ou roda do mouse | troca de arma (hotbar) |
| Espaço | pula · segurando no ar, liga o jetpack (se tiver combustível) |
| C | câmera em terceira pessoa (por cima do ombro) / primeira pessoa |
| N | chama a próxima onda agora (pula a atual, sem o bônus) |
| P | pausa (tela em preto e branco, solta o mouse) |
| R | reinicia · Enter recomeça após o fim de jogo |
| F12 | captura de tela em `capturas/` |
| F9 | imprime a posição atual no formato de `Config.SPAWN_FIXO` |
| Esc | sai |

**HUD na tela:** barra de vida com o ícone de cura do Quake e o número (fica vermelho abaixo de 25),
hotbar com os ícones das armas (a selecionada fica com moldura amarela), pontos no canto superior
direito, número da onda e o botão "[N] PROXIMA ONDA" no canto superior esquerdo, bots restantes
da onda no centro superior, aviso do item de cura pego e mira no centro. O texto usa a fonte do
console do Quake 2 (`conchars.png`). Vidas e FPS seguem no título da janela.

| Arma | Tiro |
|---|---|
| 1 Espingarda | 9 chumbos em cone, 6 de dano cada |
| 2 Metralhadora | automática, 11 tiros/s |
| 3 Lança-foguetes | foguete (modelo `rocket` do Quake 2) com fumaça e dano em área; machuca você também se estiver perto |
| 4 Railgun | raio instantâneo que atravessa todos os bots na linha, 100 de dano |
| 5 Lança-CD | dispara o CD de dados do Quake 2 (`items/keys/data_cd`) girando deitado: 40 de dano, atravessa os bots e ricocheteia até 4 vezes em paredes e chão (modelo da arma: disruptor `v_disint`) |

**Bots:** infantry (rajada curta, 60 de vida, 100 pontos), gunner (rajada longa, 90 de vida,
150 pontos) e gladiator (railgun que mira onde você estava, 160 de vida, 250 pontos, a partir
da onda 2). Cada onda tem um bot a mais e limpar a onda dá 250 × número da onda.

**Cura:** stimpack +10, kit médio +25, kit grande +50 e mega-vida +100 (deixa passar de 100,
e o excesso vai baixando devagar). É só encostar; quem está com a vida cheia não pega.
O item volta em outro lugar 8 s depois.

**Jetpack:** a mochila do Quake 2 (`items/pack`, ícone `i_pack`) aparece espalhada como os kits
de cura. Pegar dá 8 s de voo (tanque máximo de 16 s). Pule e segure Espaço para subir, e a
barra laranja acima da vida mostra o que resta. O combustível zera ao morrer.

**Spawn fixo:** o bixo sempre nasce no mesmo lugar e olhando para o mesmo lado, no começo e
depois de morrer. No terreno é a terra firme mais perto do centro, olhando para -Z. No mapa é o
`info_player_start` principal. Para escolher outro ponto, vá até ele no jogo, aperte **F9** e cole
a linha impressa no terminal em `Config.SPAWN_FIXO` (formato `{x, y, z, yaw em graus}`). Água funda não dá pé, e sair do mapa tira vida aos
poucos. São 3 vidas.

## Modelos MD2

- **Bixo** (`bixo-quake-tris.md2`, skin `bixo-quake.png`): 131 quadros. Faixas usadas
  (`Config.BIXO_*`): ataque 0–10, morte 11–30, dor 43–47, parado 48–60, andar 61–70.
- **Armas** (`tris.md2` + `skin.png` e `assets/modelos/armas/v_*`): modelos de primeira pessoa do
  Quake 2. As faixas sacar / tiro / parada vêm dos nomes
  dos quadros (`active`, `pow`, `idle`) e ficam em `Jogo.carregarArmas()`. Em terceira pessoa a
  arma fica presa no vértice da ponta do braço direito do bixo e inclina com a mira; a pegada e a
  boca saem da caixa envolvente do modelo. Em primeira pessoa é desenhada como *viewmodel*, com
  projeção própria e depth limpo.
- **Bots** (`assets/modelos/monstros/`), **itens de cura** (`assets/modelos/itens/`) e o **foguete**
  (`assets/modelos/foguete/`): também `tris.md2` + `skin.png`; as faixas dos bots ficam em `Jogo.carregarMonstros()`.
- Todos os modelos são **MD2 binários**. Os do Quake 2 para navegador (`quake2-master`) vinham em JSON
  com os mesmos campos do MD2 e foram convertidos com `ferramentas/json_para_md2.py`, que relê cada
  arquivo gerado e compara com o JSON. Para converter outro: `python3 ferramentas/json_para_md2.py caminho/tris.json`.
- `engine/ModeloMD2` põe todos os quadros num VBO só; para desenhar, os atributos 0/1 apontam para
  o quadro A e 3/4 para o quadro B, e `md2.vert` interpola com `uLerp`.
- Eixos do Quake (X frente, Y esquerda, Z cima) são convertidos para os do OpenGL na leitura.
- **Sprites** (`assets/sprites/`: explosões `s_explo2`/`s_explo3`, impacto `s_explod`, clarão
  `s_flash`) e **ícones** (`assets/pics/`: `i_health`, `p_megahealth`, `w_*`, números `num_*`/`anum_*`)
  vieram do Quake 2; na cópia, a cor de fundo da paleta (159, 91, 83) virou transparente.

## Mapas do Quake 2

O padrão é o terreno SRTM. Com `--mapa NOME`, o jogo carrega `assets/mapas/NOME.json` (a BSP do
Quake 2 já convertida para JSON no projeto `quake2-master`), `NOME.png` (atlas das texturas) e
`NOME.light.png` (atlas dos lightmaps). Também dá para fixar um mapa em `Config.MAPA`.

- **Desenho:** as faces de cada folha da BSP e dos submodelos viram triângulos. Faces de céu e
  "nodraw" ficam de fora, e as translúcidas (vidro, água) são desenhadas depois dos modelos. O
  `mapa.frag` repete a textura dentro do atlas e multiplica pelo lightmap.
- **Céu:** a skybox do `worldspawn` (`assets/ceu/NOME{rt,bk,lf,ft,up,dn}.png`), orientada pelas
  mesmas tabelas do `gl_warp.c` do Quake 2.
- **Colisão:** um ponto é sólido quando cai numa folha da BSP com `cluster < 0`. Jogador e
  bots testam o corpo (raio × altura) antes de andar, deslizam nas paredes e sobem degraus.
  Tiros, linha de visão e a câmera em terceira pessoa marcham pelo segmento.
- **Spawns:** o jogador nasce no `info_player_start`. Os bots nascem nos `info_player_deathmatch`
  e onde o mapa original tinha `monster_*`, e os itens de cura onde havia `item_*`, `weapon_*` e
  `ammo_*`. Portas (`func_door`) e triggers ficam de fora, então as passagens ficam sempre abertas.
- **Eixos:** o JSON guarda (x, z, y) do Quake. A conversão para o OpenGL é
  `(-z, y, -x) × ESCALA_MAPA` e está em `Mapa.java`.

Para usar outro mapa (base2, city1, ...), copie de `quake2-master/src/baseq2/maps/` os três
arquivos `NOME.json`, `NOME.png` e `NOME.light.png` para `assets/mapas/`. Depois copie de
`baseq2/env/` as 6 imagens do céu indicado no campo `sky` do `worldspawn` para `assets/ceu/`.
Se o céu não existir, o jogo usa só a cor de fundo.

## De onde veio cada parte

| No JogoCG | Origem | O que mudou |
|---|---|---|
| `engine/Janela`, laço com delta time em `Main` | OpengGL_Hello_World, `run()` dos CG_x, v6 | contexto 3.3 core, XWayland por padrão, redimensionamento |
| `engine/Entrada` | flags UP/DOWN/LEFT/RIGHT dos CG_x | polling + "acabou de apertar" + mouse preso (movimento relativo) + roda do mouse |
| `engine/Malha` (VAO/VBO) | VboCube, `ObjModel.load()` (Opengl06, v4–v6) | 1 VBO intercalado + VAO, sem pipeline fixo; quad e grade prontos |
| `engine/Textura` | TextureLoader | stb_image (sem AWT), mipmaps e filtro anisotrópico |
| `engine/Shader` | ShaderProgram/StaticShader (Opengl06) | erros de compilação legíveis, cache de uniforms, `#include` |
| `engine/Camera` | Mat4x4/projeções (CG_4_1), setFrustum (Opengl07), setLookAtMatrix (Opengl08) | JOML + câmera de perseguição suave |
| `mundo/Jogador` | Personagem (Opengl07/08) | anda no terreno, yaw/pitch com o mouse, pulo com gravidade, espingarda em cone |
| `mundo/Projetil`, `Explosao` | Projetil + billboard (Opengl09) | billboard montado no shader, colisão por segmento, foguete 3D, sprites animados do Quake 2 |
| `mundo/Entidade` | Object3D, `levaDano` (Opengl08/09) | colisão esfera × esfera |
| `mundo/Inimigo`, `TipoMonstro` | novo, com os monstros do Quake 2 | passeia, persegue o jogador, rajada com antecipação ou railgun, animação de ataque/dor |
| `mundo/Arma`, `Item`, `Raio`, `engine/Hud`, `shaders/hud.*` | novo | hotbar de armas, itens de cura, rastro do railgun, HUD 2D em pixels |
| `engine/ModeloMD2`, `Animacao`, `shaders/md2.vert` | novo | leitor de MD2 binário, quadros-chave interpolados na GPU |
| `mundo/Cadaver` | novo | animação de morte e afunda no chão |
| `mundo/Mapa`, `Ceu`, `Cenario`, `shaders/mapa.*`, `ceu.*` | novo, com os mapas do `quake2-master` | BSP em JSON → malha com atlas + lightmap, colisão pela árvore BSP, skybox, spawns pelas entidades |
| `mundo/Terreno` | ObjHTGsrtm + Mapa3D (Opengl09) | malha indexada, normais suaves, altura bilinear, flood fill do mar |
| `shaders/agua.vert`, `agua.frag` | onda senoidal do Opengl06_SHADERS_final | 3 senoides + normal analítica, Fresnel; máscara do mar (flood fill do Terreno) para a água não cobrir a terra |
| `filtrosCG1()` em `comum.glsl` | filtros RGB / preto e branco do CG_1 | por pixel na GPU: vermelho ao levar dano, P&B ao morrer/pausar |
| iluminação em `modelo.frag` | `dot(normal, luz)` do CG_5_2 | difusa + especular Blinn-Phong + neblina |

## Estrutura

```
JogoCG/
├── jogo.sh               build/execução sem Maven (Linux)
├── jogo.bat, jogo.ps1    idem para o Windows
├── DOCUMENTACAO.md       explicação de cada componente e recurso
├── ferramentas/          json_para_md2.py (conversor de modelos)
├── pom.xml               (opcional) para IDE / Maven
├── assets/
│   ├── modelos/          bixo-quake-tris.md2, tris.md2 (espingarda), armas/, monstros/, itens/, foguete/, cd/
│   ├── sprites/          explosões, impacto e clarão do Quake 2
│   ├── pics/             ícones de cura, de armas e números do HUD
│   ├── texturas/         atlas do terreno, brilho do tiro, fumaça
│   ├── terreno/          S28W049.hgt (SRTM, NASA Earthdata)
│   ├── mapas/            base1.json/.png/.light.png (mapa do Quake 2)
│   ├── ceu/              skybox unit1_* do Quake 2
│   └── shaders/          comum.glsl, md2.vert + modelo.frag, terreno, agua, mapa, ceu, billboard, hud (.vert/.frag)
└── src/jogo/
    ├── Main.java         laço principal
    ├── Config.java       todas as constantes ajustáveis
    ├── engine/           Janela, Entrada, Shader, Textura, Malha, ModeloMD2, Animacao, Hud, LeitorJson, Camera, Captura
    └── mundo/            Jogo (estado e desenho), Entidade, Jogador, Arma, Inimigo, TipoMonstro, Cadaver, Item, Projetil, Raio, Explosao, Cenario, Terreno, Mapa, Ceu
```

## Ideias para continuar

- Munição por arma (os ícones `a_*` do Quake 2 já servem para o HUD).
- Texto no HUD com a fonte `conchars.png` do Quake 2.
- Usar a tabela de 162 normais do MD2 em vez de recalcular as normais.
- Sombras (shadow mapping); skybox também no terreno.
- Portas dos mapas do Quake 2 abrindo (`func_door`) e elevadores (`func_plat`).
- Som com `lwjgl-openal` (tiro da espingarda, passos).
- Minimapa usando a projeção paralela/oblíqua do CG_4_1 num viewport menor.

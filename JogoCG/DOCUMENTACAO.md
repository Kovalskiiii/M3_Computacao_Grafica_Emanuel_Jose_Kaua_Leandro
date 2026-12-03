# JogoCG: documentação dos componentes

Este documento explica o que cada parte do código faz e como os recursos do jogo funcionam por
dentro. O README cobre como rodar, os controles e a origem de cada parte nos projetos da
disciplina; aqui o foco é o funcionamento.

Convenções usadas em todo o código:

- **Eixos do OpenGL:** frente = -Z, cima = +Y, direita = +X. O yaw 0 olha para -Z.
- **Unidade de mundo:** os modelos do Quake 2 são reduzidos por cerca de 0,06 (1 unidade do Quake
  ≈ 0,06 unidade de mundo). As constantes ficam em `Config`.
- **Texturas:** são invertidas na vertical ao carregar, então v = 0 é a base da imagem.

---

## 1. Arquitetura geral

```
Main  ── laço: entrada → Jogo.atualizar(dt) → Jogo.desenhar() → troca de buffers
 │
 └── Jogo ── estado da partida, listas de entidades, câmera, HUD, carregamento de recursos
      ├── Cenario (interface) ── Terreno (SRTM)  ou  Mapa (BSP do Quake 2) + Ceu
      ├── Jogador, Inimigo, Projetil, Item, Cadaver, Explosao, Raio   (todos são Entidade)
      ├── Arma, TipoMonstro, Item.Tipo                                (fichas de dados)
      └── engine/: Janela, Entrada, Shader, Textura, Malha, ModeloMD2, Animacao, Hud, Camera, Captura
```

- **`engine/`** é a camada genérica de OpenGL (janela, shaders, texturas, malhas, modelos). Ela
  não sabe nada do jogo.
- **`mundo/`** é o jogo. Jogador, bots e tiros só falam com o cenário pela interface `Cenario`,
  então funcionam igual no terreno e nos mapas do Quake 2.

### Laço principal (`Main`)

1. Lê os argumentos: `--mapa NOME`, `--captura arquivo.png` e `--quadros N` (os dois últimos
   salvam a tela depois de N quadros e fecham, para testar sem jogar).
2. Cria a `Janela` e o `Jogo`.
3. A cada quadro mede o tempo decorrido (`dt`) e chama `atualizar(dt)` e `desenhar()`. O `dt` é
   limitado a 0,05 s, para uma travada (arrastar a janela, por exemplo) não fazer o jogo dar um
   salto enorme.
4. Toda a física e as animações são multiplicadas por `dt`, então o jogo roda na mesma velocidade
   a 60 ou a 144 Hz.

---

## 2. Engine (`src/jogo/engine/`)

### `Janela`
Cria a janela GLFW com contexto **OpenGL 3.3 core** (sem pipeline fixo), MSAA 4x e vsync. Avisa
quando a janela é redimensionada, para o jogo refazer a projeção e o viewport. No Linux com Wayland
usa XWayland por padrão (`JOGO_WAYLAND=1` força Wayland nativo).

### `Entrada`
Teclado e mouse por *polling*:
- `segurando(tecla)` é verdadeiro enquanto a tecla está apertada; `apertou(tecla)` só no quadro em
  que ela foi apertada (para ações únicas como pausar).
- O mouse fica preso e escondido, e `mouseDx/Dy` entregam só o deslocamento do quadro. Logo depois
  de prender o cursor, o GLFW "teleporta" o mouse; por isso os 5 primeiros quadros e saltos acima de
  300 px são ignorados.
- `rolagem()` dá os cliques da roda do mouse (troca de arma).

### `Shader`
Compila e liga um programa GLSL a partir de `assets/shaders/`. Mostra erros de compilação
legíveis, guarda a posição dos uniforms num cache e aceita `#include "arquivo.glsl"`, usado para
compartilhar o `comum.glsl`. Como os shaders são lidos ao iniciar, dá para editá-los sem recompilar
o Java.

### `Textura`
Carrega PNG com **stb_image** (sem AWT), já invertido na vertical. Três filtros:
- `MIPMAP`: linear com mipmaps e filtro anisotrópico (padrão, texturas de mundo).
- `PIXELADO`: *nearest*, sem mipmap (ícones do HUD e atlas do mapa, para não borrar a pixel art).
- `LINEAR`: linear sem mipmap (lightmaps e céu; mipmap misturaria blocos vizinhos do atlas).

Também cria texturas de uma cor só (`cor`) e máscaras em tons de cinza (`mascara`, usada na água).

### `Malha`
Uma malha na GPU: **VAO + um VBO intercalado** `[posição xyz | normal xyz | uv]` nos atributos 0, 1
e 2, com EBO (índices) opcional. Formas prontas: `quad()`, usado por billboards e HUD, e
`grade(n, tamanho)`, usada pela água.

### `ModeloMD2` e `Animacao`
O formato **MD2** do Quake 2 guarda o modelo inteiro de novo em cada quadro-chave da animação.

- **Leitura:** lê o binário (cabeçalho, skins, coordenadas de textura, triângulos e quadros).
  Cada quadro tem uma escala e um deslocamento, e os vértices vêm em bytes.
- **Eixos:** o Quake usa x = frente, y = esquerda, z = cima. A conversão para o OpenGL é
  `(x, y, z) → (-y, z, -x)`.
- **Normais:** calculadas por quadro, pela média das normais das faces em volta de cada vértice.
  O sentido é corrigido (`sinalNormais`) para apontar para fora do modelo.
- **Animação na GPU:** todos os quadros vão para um VBO só. Para desenhar, os atributos 0/1
  apontam para o quadro A e os atributos 3/4 para o quadro B, e o `md2.vert` mistura os dois com
  `uLerp`. Nenhum vértice é reenviado a cada quadro.
- **Pontos de encaixe:** `ponto()`, `limites()` e `verticeMaisAFrente()` permitem prender coisas
  ao modelo (a arma na ponta do braço do bixo, por exemplo).

`Animacao` é uma faixa de quadros (início, fim, fps, repetir). `quadro(t, q)` diz quais dois
quadros misturar no tempo `t` e devolve o fator de mistura (0..1).

### `Camera`
Guarda as matrizes **view** e **projection** (com JOML), além dos eixos direita/cima da câmera em
coordenadas de mundo, usados para virar os billboards para a tela.

### `Hud`
Desenho 2D em **pixels**, com origem no canto superior esquerdo. Usa o `quad()` e o shader `hud`.
- `retangulo`, `moldura`, `imagem`: blocos básicos.
- `numero`: escreve números com as imagens de dígitos do Quake 2 (`num_*`, `anum_*`).
- `texto`/`textoSombra`: escreve texto com a fonte do console do Quake 2 (`conchars.png`, 16 × 16
  caracteres de 8 × 8 px na ordem ASCII). Cada letra é um recorte da textura, passado no uniform
  `uUVRet`.

### `LeitorJson`
Leitor JSON mínimo, sem bibliotecas, usado para os mapas. Objetos viram `Map`, arrays viram
`List` e números viram `Double`. `floats()` e `ints()` convertem listas grandes em arrays
primitivos.

### `Captura`
Lê o framebuffer com `glReadPixels` e salva em PNG (tecla F12 ou `--captura`).

---

## 3. Mundo (`src/jogo/mundo/`)

### `Jogo`
O centro do jogo.

- **Carregamento:** shaders, sprites, ícones, o modelo do bixo, as 5 armas, os 3 monstros, os
  tipos de item e o cenário (terreno ou mapa, conforme `--mapa`).
- **Partida:** estados `JOGANDO`, `PAUSADO`, `MORTO` e `FIM`; pontos, vidas e ondas.
  - `novaOnda()` cria `3 + onda − 1` bots. O gladiator só aparece a partir da onda 2.
  - Limpar a onda dá `250 × onda` pontos. A tecla **N** pula para a próxima onda, sem o bônus.
- **`atualizar(dt)`:** teclas globais (pausa, reinício, câmera, F9, F12, N), atualização de todas
  as entidades, remoção dos mortos, reaparecimento de itens, queda da vida acima de 100 e câmera.
- **Câmera:** veja a seção 4.2.
- **`desenhar()`:** a ordem de desenho está na seção 4.10.
- **Serviços para as entidades:** `disparar`, `explosao`, `faisca`, `clarao`, `fumaca`,
  `explosaoEmArea`, `criarRaio`, `criarCadaver`, `itemPego`, `fimDoRaio` e `pontoMirado`.
- **`prepararShader(s)`:** envia os uniforms comuns a qualquer shader 3D: view, projeção, posição
  da câmera, direção do sol, cor do céu, neblina e filtros de cor.

### `Entidade`
Base de tudo que existe no mundo: posição, velocidade, raio de colisão, vida, flag `vivo` e o
"piscar" ao levar dano.
- `colide(outra)`: esfera × esfera, `dist² < (r1 + r2)²`.
- `colideSegmento(a, b, r)`: o segmento entre a posição anterior e a atual de um projétil contra a
  esfera. Assim um tiro rápido não atravessa o alvo entre dois quadros.

### `Jogador`
O bixo controlado pelo jogador. `pos` é o centro do corpo; os pés ficam em `pos.y − BIXO_CENTRO`.
- **Mira:** o mouse muda yaw e pitch (pitch limitado). Os vetores `frente` (horizontal), `direita`
  e `mira` (com pitch) são recalculados a cada quadro.
- **Movimento:** WASD relativo ao yaw, Shift corre. Antes de andar testa se o corpo cabe no lugar
  novo (`cenario.livre`); se não couber, tenta só X e só Z, o que faz o bixo **deslizar** pela
  parede.
- **Pulo e gravidade:** `velY` sofre gravidade. O chão é procurado **antes** de cair, para uma
  queda rápida não atravessar o piso. Se a cabeça bate no teto, `velY` zera. A procura do chão
  começa um `DEGRAU` acima dos pés, o que faz o bixo subir escadas sem pular.
- **Jetpack:** no ar, segurando Espaço e com combustível, soma um empuxo maior que a gravidade
  (limitado a `JETPACK_VEL_MAX`) e gasta 1 s de combustível por segundo. Solta fumaça e desenha uma
  chama no `bocalJato`.
- **Armas:** teclas 1 a 5 ou roda do mouse. Cada arma tem as animações sacar / tiro / parada. Armas
  automáticas atiram enquanto o botão está apertado; as outras, um tiro por clique.
- **Tiro:** veja a seção 4.3.
- **Matrizes:** o corpo é desenhado na posição dos pés, girado pelo yaw. A arma fica presa ao
  vértice da ponta do braço direito e inclina com o pitch.
- **Morte:** sair da área do cenário tira vida aos poucos, e cair abaixo de `limiteQueda` mata.

### `Arma`
Ficha de uma arma: modelo de primeira pessoa (MD2), ícone, animações, tipo de disparo, cadência,
dano, número de projéteis, espalhamento e se é automática. A **pegada** e a **boca**, usadas em
terceira pessoa, saem da caixa envolvente do quadro "parada": a pegada no quarto de trás do modelo,
a boca na ponta da frente.

| Arma | Disparo | Detalhe |
|---|---|---|
| Espingarda | `CHUMBO` | 9 balas em cone, 6 de dano cada |
| Metralhadora | `BALA` | automática, 0,09 s entre tiros |
| Lança-foguetes | `FOGUETE` | projétil 3D com dano em área |
| Railgun | `RAIL` | raio instantâneo que atravessa todos os bots na linha |
| Lança-CD | `CD` | disco que atravessa bots e ricocheteia |

### `Inimigo` e `TipoMonstro`
`TipoMonstro` é a ficha de um monstro: modelo, escala, animações (parado, correr, ataque, dor,
morte), vida, velocidade, tipo de ataque, dano, recarga e pontos. `Inimigo` é o bot em si.

O comportamento roda a cada quadro:
1. **Visão:** só "vê" o jogador se estiver a menos de `VISAO_INIMIGO` e com **linha de visão**
   livre. A linha de visão é uma marcha pelo segmento contra o cenário, refeita a cada 0,3 s porque
   custa caro.
2. **Movimento:** sem ver o jogador, passeia até pontos sorteados; vendo, vira suavemente para ele
   e se aproxima sem chegar perto demais. Para enquanto ataca ou sente dor. Desliza nas paredes
   como o jogador e é empurrado para longe de outros bots.
3. **Ataque:**
   - `RAJADA` (infantry, gunner): várias balas espaçadas de 0,12 s, mirando onde o jogador
     **estará**, pela velocidade dele (mira de antecipação).
   - `RAIL` (gladiator): guarda a posição do jogador no início da animação e dispara um raio
     instantâneo nesse ponto no meio dela, então dá para desviar andando.
4. **Dor e morte:** levar dano toca a animação de dor. Ao morrer, vira um `Cadaver`.

### `Projetil`
- `BALA`: billboard brilhante.
- `FOGUETE`: modelo `rocket` do Quake 2 apontado na direção do voo. Solta fumaça e explode com dano
  em área (`explosaoEmArea`: o dano cai com a distância, e o próprio jogador leva metade).
- `CD`: o modelo `data_cd` girando deitado. **Atravessa** os bots, guardando quem já acertou para
  cada um levar dano uma vez, e **ricocheteia** até `RICOCHETES_CD` vezes.

Colisão a cada quadro: o segmento entre a posição anterior e a atual contra o cenário
(`colisaoSegmento`) e contra as esferas dos alvos.

**Ricochete:** a normal da superfície é estimada testando cada eixo separado. Se andar só em X a
partir do último ponto livre já entra no sólido, a parede é perpendicular a X e `vx` inverte; o
mesmo vale para Y e Z. Numa quina, todos invertem e o CD volta pelo caminho.

### `Item`
Item consumível que gira e flutua. `Item.Tipo` guarda o modelo, o ícone, a cura, o limite de vida,
a escala, a chance de sortear e o combustível de jetpack (0 = item de cura).

| Item | Efeito | Chance |
|---|---|---|
| Stimpack | +10 de vida (até 100) | 38% |
| Kit médio | +25 | 27% |
| Kit grande | +50 | 16% |
| Mega-vida | +100 (até 200; o excesso cai 2/s) | 6% |
| Jetpack (mochila `pack`) | +8 s de voo (tanque de até 16 s) | 13% |

O item só é pego se ainda couber: vida abaixo do limite ou tanque não cheio. Pego, ele volta em
outro lugar depois de `ITEM_REAPARECER` segundos.

### `Cadaver`, `Explosao` e `Raio`
- **`Cadaver`:** toca a animação de morte do MD2, fica um tempo no chão e afunda.
- **`Explosao`:** sprite animado do Quake 2 (explosões, impacto, clarão, fumaça) desenhado como
  billboard. Troca de imagem ao longo da duração e pode subir (fumaça).
- **`Raio`:** rastro do railgun. Um núcleo reto de billboards ao longo do segmento e uma espiral em
  volta, que somem em menos de um segundo.

### `Cenario` (interface)
Tudo o que o resto do jogo precisa saber do mundo:

| Método | Para quê |
|---|---|
| `chao(x, yTopo, z)` | altura do chão abaixo de um ponto |
| `solido(x, y, z)` | se o ponto está dentro de terra ou parede |
| `livre(x, pes, z, raio, altura)` | se um corpo cabe naquela posição |
| `colisaoSegmento(a, b)` | primeiro ponto sólido do segmento (marcha em passos de `passo()`), ou null |
| `visivel(a, b)` | se o segmento está livre (linha de visão) |
| `inicioJogador`, `pontoInimigo`, `pontoItem` | onde nascem jogador, bots e itens |
| `desenharCeu`, `desenharOpaco`, `desenharTransparente` | desenho em três etapas |
| `corCeu`, `neblina`, `dentroDaArea`, `limiteQueda` | aparência e limites |

### `Terreno`
Relevo real a partir do arquivo **SRTM `.hgt`** (tile S28W049, Grande Florianópolis).
- **Formato .hgt:** grade quadrada de inteiros de 16 bits *big-endian* (altura em metros), linha 0
  ao norte; −32768 significa "sem dado".
- **Redução:** média de blocos 4 × 4 de amostras (3601² → 900² vértices). As alturas são
  exageradas por `TERRENO_ESCALA_ALTURA`.
- **Mar por *flood fill*:** só é mar o que é baixo **e** está ligado à borda do mapa, por busca em
  largura. Sem isso, o ruído do SRTM em planícies baixas viraria poças no meio da terra. O fundo do
  mar é rebaixado e o resultado vira a máscara da água.
- **Malha:** indexada, com normais suaves por diferenças centrais:
  `n = (h(i−1) − h(i+1), 2·célula, h(j−1) − h(j+1))`.
- **Altura em qualquer ponto:** interpolação bilinear, o que evita "degraus" na colisão.
- **Cenário:** sólido = abaixo do chão; livre = dentro do mapa e fora da água funda; o spawn é a
  terra firme mais perto do centro (sorteio com semente fixa).

### `Mapa`
Mapa do Quake 2 a partir da BSP convertida para JSON (`assets/mapas/NOME.json`), com o atlas das
texturas (`NOME.png`) e o atlas dos lightmaps (`NOME.light.png`).

- **Eixos:** o JSON vem como (X, Z, Y) do Quake, espelhado. A conversão é
  `GL = ESCALA_MAPA · (−jz, jy, −jx)`, a mesma orientação dos modelos MD2.
- **Quais faces:** as do mundo (modelo 0) e as dos submodelos, exceto portas (`func_door*`),
  gatilhos (`trigger_*`) e `func_areaportal`. Faces de céu e *nodraw* ficam de fora.
- **Triangulação:** cada face é um polígono convexo (lista de arestas), triangulado em leque.
- **Vértice (16 floats):** posição, coordenada de textura em texels, origem e tamanho da textura no
  atlas, coordenada do lightmap, origem e tamanho do lightmap, e alfa.
- **Translúcidos:** faces com `TRANS33`/`TRANS66` (vidro, água) vão para outra malha, desenhada
  depois dos modelos.
- **Colisão pela árvore BSP:** cada nó divide o espaço por um plano. Descendo a árvore com um ponto
  (`dot(n, p) − d < 0` vai para trás), chega-se a uma **folha**. Folha com `cluster < 0` é o
  interior de uma parede: o ponto é **sólido**.
  - `chao()` desce em passos até achar o sólido e refina por bisseção.
  - `livre()` testa a coluna do corpo em 3 alturas e 9 pontos (centro e 8 em volta).
- **Entidades:** `info_player_start` é o spawn do jogador. Os bots nascem nos
  `info_player_deathmatch` e onde havia `monster_*`; os itens nascem onde havia `item_*`,
  `weapon_*` e `ammo_*`. A chave `sky` do `worldspawn` diz qual céu usar.

### `Ceu`
Skybox do Quake 2: 6 quadrados em volta da câmera com as imagens `NOME{rt,bk,lf,ft,up,dn}.png`. A
orientação de cada imagem segue as tabelas `skytexorder` e `st_to_vec` do `gl_warp.c` do Quake 2,
convertidas para os eixos do OpenGL. É desenhado primeiro, sem escrever no depth buffer.

---

## 4. Recursos, de ponta a ponta

### 4.1 Animação por quadros-chave
`Animacao.quadro()` → quadros A e B e o fator `t` → `ModeloMD2.desenhar(a, b)` aponta os atributos
→ `md2.vert` faz `mix(posA, posB, uLerp)` e `mix(normalA, normalB, uLerp)`. Corpo, bots, armas,
cadáveres e itens usam o mesmo caminho.

### 4.2 Câmera
- **Terceira pessoa ("por cima do ombro"):** o pivô fica ao lado do corpo (`OMBRO_CAMERA`) e a
  câmera fica `DIST_CAMERA` atrás, ao longo da mira. Os segmentos corpo → pivô → câmera são
  testados contra o cenário, e a câmera é puxada para antes da parede, para não atravessar paredes
  nem entrar no morro.
- **Primeira pessoa (tecla C):** a câmera fica nos olhos do bixo, e a arma é desenhada como
  *viewmodel*, com projeção própria (`FOV_ARMA_GRAUS`) e depth buffer limpo, então nunca entra na
  parede. Ela balança ao andar.
- **Morto:** a câmera orbita devagar o local da morte.

### 4.3 Mira e tiro
`pontoMirado()` lança um raio do centro da tela contra o cenário e contra as esferas dos bots
(raio × esfera: `|o + t·d − c|² = r²`) e acha o ponto que a mira mostra. Os tiros saem da **boca da
arma** em direção a esse ponto, então acertam o que a mira mostra mesmo em terceira pessoa. Em
terceira pessoa o raio ignora o trecho entre a câmera e o bixo.

### 4.4 Colisão (resumo)
| O quê | Contra o quê | Como |
|---|---|---|
| Jogador / bot | cenário | `livre()` antes de andar + deslizar por eixo; `chao()` para os pés |
| Projétil | cenário | `colisaoSegmento` (marcha em passos menores que a parede mais fina) |
| Projétil | entidades | segmento × esfera |
| Jogador | item | esfera × esfera |
| Câmera | cenário | `colisaoSegmento` nos segmentos corpo → pivô → câmera |
| Linha de visão | cenário | `visivel()` |

No terreno "sólido" é estar abaixo da altura do chão; no mapa é cair numa folha sólida da BSP.

### 4.5 Ondas e pontuação
Cada bot morto dá os pontos do seu tipo (100 / 150 / 250). Quando a lista de bots esvazia, a
próxima onda começa com um bot a mais. O HUD mostra a onda, os bots restantes e o botão
"[N] PROXIMA ONDA".

### 4.6 HUD
Desenhado por último, em pixels, numa escala que acompanha a altura da janela.
- **Embaixo à esquerda:** barra de vida com o ícone de cura e o número (vermelho e piscando abaixo
  de 25). Acima dela, a barra do jetpack, quando há combustível.
- **Embaixo no centro:** hotbar com os ícones das armas; a selecionada tem moldura amarela.
- **Em cima:** onda à esquerda, bots restantes no centro e pontos à direita.
- **Centro:** mira e o aviso do item pego.

Em janelas estreitas os painéis se reposicionam para não se sobrepor.

### 4.7 Iluminação, neblina e filtros
- **Modelos e terreno:** luz ambiente + difusa `max(dot(n, L), 0)` + especular Blinn-Phong.
- **Mapas:** a luz vem pronta do lightmap.
- **Neblina:** linear entre `uNeblina.x` e `uNeblina.y`, misturando com a cor do céu.
- **Filtros de cor** (em `comum.glsl`, por pixel): multiplicador RGB, para a tela avermelhar ao
  levar dano, e mistura para preto e branco, ao morrer ou pausar.

### 4.8 Água
Uma grade grande no nível do mar. O vertex shader soma três senoides e calcula a **normal exata
pelas derivadas parciais**. O fragment shader aplica Fresnel (olhando rasante reflete mais o céu),
brilho do sol e **descarta** os pixels sobre a terra, usando a máscara do *flood fill*.

### 4.9 Spawn fixo
O jogador nasce sempre no mesmo lugar: no terreno, a terra firme mais perto do centro, olhando
para −Z; no mapa, o `info_player_start` principal. `Config.SPAWN_FIXO = {x, y, z, yawGraus}`
substitui esse ponto; a tecla **F9** imprime a posição atual nesse formato.

### 4.10 Ordem de desenho de um quadro
1. **Céu** (skybox do mapa, ou só a cor de fundo no terreno), sem depth.
2. **Cenário opaco** (terreno ou faces opacas do mapa).
3. **Modelos MD2:** itens, cadáveres, bots, foguetes, CDs e o bixo.
4. **Cenário transparente:** água do terreno, vidro e água do mapa.
5. **Billboards** sem escrever no depth: explosões e fumaça com mistura normal; tiros, raios e a
   chama do jetpack com mistura **aditiva** (brilham).
6. **Arma em primeira pessoa**, com o depth limpo.
7. **HUD 2D.**

---

## 5. Shaders (`assets/shaders/`)

| Arquivo | Usado em | O que faz |
|---|---|---|
| `comum.glsl` | incluído pelos fragment shaders | uniforms de luz, céu, neblina e filtros; `aplicarNeblina`, `filtrosCG1` e `amostrarAtlas` (repetição espelhada do atlas 2 × 2 com gradiente limitado, sem emendas nem vazamento entre quadrantes) |
| `md2.vert` + `modelo.frag` | modelos MD2 | interpolação de quadros; iluminação, cor e brilho de dano |
| `terreno.vert/.frag` | terreno | mistura grama, areia e rocha do atlas por altura e inclinação, com variação de grande escala para quebrar a repetição |
| `agua.vert/.frag` | água | ondas, normal analítica, Fresnel, máscara do mar |
| `mapa.vert/.frag` | mapas do Quake 2 | repete a textura dentro do retângulo do atlas (`mod` sempre positivo) e multiplica pelo lightmap (curva `1 − (1 − L)³`, que clareia as sombras) |
| `ceu.vert/.frag` | skybox | usa só a rotação da view (`mat3`) e `z = w`, o que joga o céu no fundo |
| `billboard.vert/.frag` | sprites, tiros, raios | monta o quad com os eixos da câmera (sempre de frente) e descarta pixels transparentes |
| `hud.vert/.frag` | HUD | converte um retângulo em pixels em coordenadas de tela; recorta a textura com `uUVRet` (letras da fonte) |

---

## 6. Recursos e ferramentas

| Pasta | Conteúdo |
|---|---|
| `assets/modelos/` | `bixo-quake-tris.md2`, `tris.md2` (espingarda), `armas/`, `monstros/`, `itens/`, `foguete/`, `cd/`: cada um com `tris.md2` + `skin.png` |
| `assets/sprites/` | explosões, impacto e clarão do Quake 2 (fundo rosa da paleta já transparente) |
| `assets/pics/` | ícones das armas e dos itens, dígitos do HUD e a fonte `conchars.png` |
| `assets/texturas/` | atlas do terreno, brilho do tiro, fumaça |
| `assets/terreno/` | `S28W049.hgt` (SRTM) |
| `assets/mapas/`, `assets/ceu/` | mapa `base1` (BSP em JSON + atlas) e o céu `unit1_` |
| `ferramentas/json_para_md2.py` | converte os modelos em JSON do quake2 para navegador em MD2 binário e confere relendo o arquivo gerado |
| `jogo.sh`, `jogo.bat` / `jogo.ps1` | build e execução sem Maven (Linux / Windows) |

---

## 7. `Config`: onde ajustar

Todas as constantes ajustáveis ficam em `src/jogo/Config.java`, agrupadas por assunto:

| Grupo | Constantes principais |
|---|---|
| Janela e câmera | `LARGURA`, `ALTURA`, `FOV_GRAUS`, `FOV_ARMA_GRAUS`, `DIST_CAMERA`, `OMBRO_CAMERA`, neblina, `COR_CEU` |
| Cenário | `MAPA`, `ESCALA_MAPA`, `RAIO_PAREDE`, `ALTURA_CORPO`, `ALTURA_MONSTRO`, `DEGRAU` |
| Terreno | `ARQUIVO_TERRENO`, `TERRENO_REDUCAO`, `TERRENO_CELULA`, `TERRENO_ESCALA_ALTURA`, `AGUA_FUNDA` |
| Bixo | `ESCALA_BIXO`, `BIXO_CENTRO`, `BIXO_RAIO` e as faixas de animação `BIXO_*` |
| Jogador e armas | `VEL_ANDAR`, `VEL_CORRER`, `GRAVIDADE`, `VEL_PULO`, `SENS_MOUSE`, `VEL_TIRO`, `VEL_FOGUETE`, `RAIO_FOGUETE`, `VIDAS` |
| Bots | `ESCALA_MONSTRO`, `INIMIGOS_ONDA_1`, `VISAO_INIMIGO`, `ALCANCE_TIRO_INIMIGO`, `VEL_TIRO_INIMIGO` |
| Spawn, jetpack e CD | `SPAWN_FIXO`, `JETPACK_*`, `VEL_CD`, `RICOCHETES_CD`, `ESCALA_CD` |
| Itens | `ITENS`, `ITEM_ALTURA`, `ITEM_REAPARECER` |

As fichas de cada arma, monstro e item (dano, cadência, vida, chance) ficam em
`Jogo.carregarArmas()`, `carregarMonstros()` e `carregarItens()`.

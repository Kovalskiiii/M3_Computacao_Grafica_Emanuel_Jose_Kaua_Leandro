// Funções compartilhadas pelos fragment shaders (incluídas via #include "comum.glsl").

uniform vec3 uCamPos;
uniform vec3 uLuzDir;     // direção PARA o sol (normalizada)
uniform vec3 uCorCeu;
uniform vec3 uNeblina;    // x = início, y = fim
uniform vec3 uFiltro;     // multiplicador RGB
uniform float uCinza;     // 0 = colorido, 1 = preto e branco

float fatorNeblina(vec3 posMundo) {
    return smoothstep(uNeblina.x, uNeblina.y, distance(posMundo, uCamPos));
}

vec3 aplicarNeblina(vec3 cor, vec3 posMundo) {
    return mix(cor, uCorCeu, fatorNeblina(posMundo));
}

// Amostra um quadrante (1/4) de um atlas 2x2 repetindo-o pelo mundo na coordenada p.
// - repetição espelhada (0→1→0...): as imagens não são tileáveis, assim não aparece emenda;
// - textureGrad com as derivadas da coordenada contínua: o mipmap não "pula" na dobra;
// - o gradiente é limitado (mipmap no máx. nível 3) e há margem na borda do quadrante,
//   senão de longe a cor do quadrante vizinho vaza e desenha linhas de grade.
vec3 amostrarAtlas(sampler2D atlas, vec2 canto, vec2 p) {
    const float MARGEM = 0.03, ESCALA = 0.5 - 2.0 * MARGEM, GRAD_MAX = 8.0 / 512.0;
    vec2 espelho = 1.0 - abs(1.0 - 2.0 * fract(p * 0.5));
    vec2 gx = dFdx(p) * ESCALA, gy = dFdy(p) * ESCALA;
    if (length(gx) > GRAD_MAX) gx = normalize(gx) * GRAD_MAX;
    if (length(gy) > GRAD_MAX) gy = normalize(gy) * GRAD_MAX;
    return textureGrad(atlas, canto + MARGEM + espelho * ESCALA, gx, gy).rgb;
}

vec3 filtrosCG1(vec3 c) {
    c *= uFiltro;
    float media = (c.r + c.g + c.b) / 3.0;
    return mix(c, vec3(media), uCinza);
}

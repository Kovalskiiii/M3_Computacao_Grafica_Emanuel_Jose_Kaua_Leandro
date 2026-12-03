#version 330 core
#include "comum.glsl"

in vec3 vPosMundo;
in vec3 vNormal;

// terreno_atlas.png é um atlas 2x2; com a imagem invertida no carregamento, os cantos (UV) ficam:
//   água (0.0,0.5)  areia (0.5,0.5)
//   grama (0.0,0.0) rocha (0.5,0.0)
uniform sampler2D uTex;

out vec4 corFinal;

vec3 quadrante(vec2 canto, vec2 p) { return amostrarAtlas(uTex, canto, p); }

void main() {
    vec3 n = normalize(vNormal);
    vec2 p = vPosMundo.xz / 10.0;
    float h = vPosMundo.y;

    vec3 areia = quadrante(vec2(0.5, 0.5), p);
    vec3 grama = quadrante(vec2(0.0, 0.0), p);
    vec3 rocha = quadrante(vec2(0.5, 0.0), p * 0.7);

    // mistura por altura e inclinação
    float pesoAreia = 1.0 - smoothstep(0.08, 0.30, h); // praia: até ~5 m de altitude
    float pesoRocha = clamp(smoothstep(0.18, 0.40, 1.0 - n.y) + smoothstep(11.0, 16.0, h), 0.0, 1.0);
    vec3 base = mix(grama, areia, pesoAreia);
    base = mix(base, rocha, pesoRocha);

    // variação de grande escala para quebrar a repetição da textura
    base *= 0.85 + 0.3 * quadrante(vec2(0.0, 0.0), p * 0.043).g;

    float dif = max(dot(n, uLuzDir), 0.0);
    vec3 c = base * (0.40 + 0.70 * dif);

    c = aplicarNeblina(c, vPosMundo);
    corFinal = vec4(filtrosCG1(c), 1.0);
}

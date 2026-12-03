#version 330 core
#include "comum.glsl"

in vec3 vPosMundo;
in vec2 vST, vTexOrigem, vTexTam, vLM, vLMOrigem, vLMTam;
in float vAlfa;

uniform sampler2D uAtlas;      // todas as texturas do mapa num atlas só (pixels, origem no topo)
uniform sampler2D uLightmap;   // iluminação pré-calculada, também em atlas
uniform vec2 uAtlasTam;
uniform vec2 uLightmapTam;

out vec4 corFinal;

// resto da divisão sempre positivo (coordenadas negativas também repetem)
vec2 mod2(vec2 a, vec2 b) { return mod(mod(a, b) + b, b); }

// as imagens são carregadas invertidas (v = 0 embaixo): converte pixel (y para baixo) em uv
vec2 uvAtlas(vec2 px, vec2 tam) { return vec2(px.x, tam.y - px.y) / tam; }

void main() {
    vec4 cor = texture(uAtlas, uvAtlas(vTexOrigem + mod2(vST, vTexTam), uAtlasTam));
    vec3 luz = vec3(1.0);
    if (vLMTam.x > 0.0) {
        luz = texture(uLightmap, uvAtlas(vLMOrigem + mod2(vLM, vLMTam), uLightmapTam)).rgb;
        luz = 1.0 - pow(1.0 - luz, vec3(3.0)); // mesma curva do quake2 para navegador (clareia as sombras)
    }
    vec3 c = aplicarNeblina(cor.rgb * luz, vPosMundo);
    corFinal = vec4(filtrosCG1(c), vAlfa);
}

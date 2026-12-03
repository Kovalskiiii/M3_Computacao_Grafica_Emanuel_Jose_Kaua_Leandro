#version 330 core
#include "comum.glsl"

in vec3 vPosMundo;
in vec3 vNormal;

uniform sampler2D uTex;   // atlas do terreno: quadrante da água
uniform float uTempo;
uniform sampler2D uMascara;   // 1 = mar, 0 = terra (vem do flood fill do Terreno)
uniform vec3 uMascaraParam;   // meio do mapa, tamanho da célula, vértices por lado

out vec4 corFinal;

void main() {
    // Só há água no mar: sobre a terra (lagoas de ruído, planícies baixas, praias) o pixel é descartado.
    // Fora do mapa a borda da máscara é esticada, e a borda do tile SRTM é mar.
    vec2 m = ((vPosMundo.xz + uMascaraParam.x) / uMascaraParam.y + 0.5) / uMascaraParam.z;
    if (texture(uMascara, m).r < 0.3) discard;

    vec3 n = normalize(vNormal);
    vec3 V = normalize(uCamPos - vPosMundo);

    vec2 p = vPosMundo.xz / 14.0 + vec2(uTempo * 0.02, uTempo * 0.013);
    vec3 tex = amostrarAtlas(uTex, vec2(0.0, 0.5), p); // quadrante da água
    vec3 base = mix(vec3(0.03, 0.18, 0.30), tex, 0.55);

    // Fresnel: olhando rasante a água reflete mais o céu
    float fresnel = pow(1.0 - max(dot(n, V), 0.0), 3.0);
    vec3 c = mix(base * (0.5 + 0.5 * max(dot(n, uLuzDir), 0.0)), uCorCeu, fresnel * 0.7);
    c += pow(max(dot(reflect(-uLuzDir, n), V), 0.0), 80.0) * 0.8; // brilho do sol

    c = aplicarNeblina(c, vPosMundo);
    corFinal = vec4(filtrosCG1(c), mix(0.75, 0.95, fresnel));
}

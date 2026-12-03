#version 330 core
#include "comum.glsl"

in vec3 vPosMundo;
in vec3 vNormal;
in vec2 vUV;

uniform sampler2D uTex;
uniform vec3 uCor;      // multiplica a textura (ex.: inimigos avermelhados)
uniform float uBrilho;  // 0..1: clareia o modelo quando leva dano

out vec4 corFinal;

void main() {
    vec3 n = normalize(vNormal);
    vec3 V = normalize(uCamPos - vPosMundo);
    if (dot(n, V) < 0.0) n = -n; // face vista por trás

    vec3 base = texture(uTex, vUV).rgb * uCor;

    // ambiente + difusa + especular Blinn-Phong
    float dif = max(dot(n, uLuzDir), 0.0);
    float esp = pow(max(dot(n, normalize(uLuzDir + V)), 0.0), 32.0) * 0.35;
    vec3 c = base * (0.35 + 0.75 * dif) + esp;

    c = mix(c, vec3(1.0), uBrilho);
    c = aplicarNeblina(c, vPosMundo);
    corFinal = vec4(filtrosCG1(c), 1.0);
}

#version 330 core
#include "comum.glsl"

in vec2 vUV;
in vec3 vPosMundo;

uniform sampler2D uTex;
uniform vec4 uCor;

out vec4 corFinal;

void main() {
    vec4 t = texture(uTex, vUV) * uCor;
    if (t.a < 0.03) discard;
    t.a *= 1.0 - fatorNeblina(vPosMundo);
    corFinal = vec4(filtrosCG1(t.rgb), t.a);
}

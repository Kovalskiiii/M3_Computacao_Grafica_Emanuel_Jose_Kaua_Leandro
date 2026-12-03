#version 330 core
#include "comum.glsl"

in vec2 vUV;
uniform sampler2D uTex;
out vec4 corFinal;

void main() {
    corFinal = vec4(filtrosCG1(texture(uTex, vUV).rgb), 1.0);
}

#version 330 core
in vec2 vUV;

uniform sampler2D uTex;
uniform vec4 uCor;

out vec4 corFinal;

void main() {
    vec4 c = texture(uTex, vUV) * uCor;
    if (c.a < 0.01) discard;
    corFinal = c;
}

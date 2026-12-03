#version 330 core
// HUD 2D: o quad unitário (de Malha.quad, -0.5..0.5) vira um retângulo em pixels da tela.
layout(location = 0) in vec3 aPos;
layout(location = 2) in vec2 aUV;

uniform vec2 uTela;      // largura, altura da janela em pixels
uniform vec4 uRet;       // x, y (canto superior esquerdo), largura, altura em pixels
uniform vec4 uUVRet;     // recorte da textura: u0, v0, u1, v1

out vec2 vUV;

void main() {
    vec2 p = uRet.xy + (aPos.xy + 0.5) * vec2(uRet.z, -uRet.w) + vec2(0.0, uRet.w);
    // pixels (y para baixo) -> coordenadas normalizadas (-1..1, y para cima)
    gl_Position = vec4(p.x / uTela.x * 2.0 - 1.0, 1.0 - p.y / uTela.y * 2.0, 0.0, 1.0);
    vUV = mix(uUVRet.xy, uUVRet.zw, aUV);
}

#version 330 core
// O quad é montado com os eixos direita/cima da câmera: sempre de frente para a tela.
layout(location = 0) in vec3 aPos;
layout(location = 2) in vec2 aUV;

uniform mat4 uView;
uniform mat4 uProj;
uniform vec3 uCentro;
uniform vec3 uCamDireita;
uniform vec3 uCamCima;
uniform float uTamanho;
uniform float uRot;

out vec2 vUV;
out vec3 vPosMundo;

void main() {
    float c = cos(uRot), s = sin(uRot);
    vec2 q = vec2(c * aPos.x - s * aPos.y, s * aPos.x + c * aPos.y);
    vec3 w = uCentro + (uCamDireita * q.x + uCamCima * q.y) * uTamanho;
    vPosMundo = w;
    vUV = aUV;
    gl_Position = uProj * uView * vec4(w, 1.0);
}

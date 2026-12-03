#version 330 core
// Skybox: só a rotação da câmera (mat3 da view), sem translação; z = w joga o céu no fundo.
layout(location = 0) in vec3 aPos;
layout(location = 2) in vec2 aUV;

uniform mat4 uView;
uniform mat4 uProj;

out vec2 vUV;

void main() {
    vUV = aUV;
    vec4 p = uProj * vec4(mat3(uView) * aPos, 1.0);
    gl_Position = p.xyww;
}

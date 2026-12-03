#version 330 core
// Interpolação linear entre os quadros A e B (animação por quadros-chave na GPU).
layout(location = 0) in vec3 aPosA;
layout(location = 1) in vec3 aNormalA;
layout(location = 2) in vec2 aUV;
layout(location = 3) in vec3 aPosB;
layout(location = 4) in vec3 aNormalB;

uniform mat4 uModel;
uniform mat4 uView;
uniform mat4 uProj;
uniform float uLerp; // 0 = quadro A, 1 = quadro B

out vec3 vPosMundo;
out vec3 vNormal;
out vec2 vUV;

void main() {
    vec4 p = uModel * vec4(mix(aPosA, aPosB, uLerp), 1.0);
    vPosMundo = p.xyz;
    vNormal = mat3(uModel) * mix(aNormalA, aNormalB, uLerp); // escala uniforme
    vUV = aUV;
    gl_Position = uProj * uView * p;
}

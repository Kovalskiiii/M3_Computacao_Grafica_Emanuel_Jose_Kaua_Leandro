#version 330 core
// Ondas: soma de três senoides; a normal vem das derivadas parciais da altura.
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUV;

uniform mat4 uModel;
uniform mat4 uView;
uniform mat4 uProj;
uniform float uTempo;

out vec3 vPosMundo;
out vec3 vNormal;

void main() {
    vec4 p = uModel * vec4(aPos, 1.0);

    float a1 = p.x * 0.08 + uTempo * 1.3;
    float a2 = p.z * 0.11 + uTempo * 0.9;
    float a3 = (p.x + p.z) * 0.21 + uTempo * 2.1;
    p.y += sin(a1) * 0.25 + sin(a2) * 0.20 + sin(a3) * 0.08;

    float dx = cos(a1) * 0.25 * 0.08 + cos(a3) * 0.08 * 0.21;
    float dz = cos(a2) * 0.20 * 0.11 + cos(a3) * 0.08 * 0.21;
    vNormal = normalize(vec3(-dx, 1.0, -dz));

    vPosMundo = p.xyz;
    gl_Position = uProj * uView * p;
}

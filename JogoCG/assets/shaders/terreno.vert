#version 330 core
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec2 aUV;

uniform mat4 uModel;
uniform mat4 uView;
uniform mat4 uProj;

out vec3 vPosMundo;
out vec3 vNormal;

void main() {
    vec4 p = uModel * vec4(aPos, 1.0);
    vPosMundo = p.xyz;
    vNormal = mat3(uModel) * aNormal;
    gl_Position = uProj * uView * p;
}

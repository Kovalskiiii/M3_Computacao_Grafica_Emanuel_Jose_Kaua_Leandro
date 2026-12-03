#version 330 core
// Mapa do Quake 2: cada vértice traz a coordenada de textura (s,t em texels), o retângulo da sua
// textura no atlas e o mesmo para o lightmap. A repetição (mod) é feita no fragment shader.
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec2 aST;
layout(location = 2) in vec2 aTexOrigem;
layout(location = 3) in vec2 aTexTam;
layout(location = 4) in vec2 aLM;
layout(location = 5) in vec2 aLMOrigem;
layout(location = 6) in vec2 aLMTam;
layout(location = 7) in float aAlfa;

uniform mat4 uView;
uniform mat4 uProj;

out vec3 vPosMundo;
out vec2 vST, vTexOrigem, vTexTam, vLM, vLMOrigem, vLMTam;
out float vAlfa;

void main() {
    vPosMundo = aPos;
    vST = aST; vTexOrigem = aTexOrigem; vTexTam = aTexTam;
    vLM = aLM; vLMOrigem = aLMOrigem; vLMTam = aLMTam;
    vAlfa = aAlfa;
    gl_Position = uProj * uView * vec4(aPos, 1.0);
}

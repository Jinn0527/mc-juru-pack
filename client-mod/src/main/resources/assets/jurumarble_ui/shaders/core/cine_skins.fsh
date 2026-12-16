#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 스킨 다섯 장을 옆으로 이어 붙임. 안 쓰는 왼쪽 위 칸에는 얇은 팔인지 적어 둠 (S.y 를 둘씩 나눈 자리)
uniform sampler2D TexA;
uniform sampler2D TexB;
uniform sampler2D TexC;
uniform sampler2D TexD;
uniform sampler2D TexE;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 c = ivec2(gl_FragCoord.xy); int n = c.x / 64; c.x -= n * 64;
    fragColor = n == 0 ? texelFetch(TexA, c, 0) : n == 1 ? texelFetch(TexB, c, 0) : n == 2 ? texelFetch(TexC, c, 0) : n == 3 ? texelFetch(TexD, c, 0) : texelFetch(TexE, c, 0);
    if (c.x < 2 && c.y < 2) fragColor = vec4(float((int(S.y + 0.5) >> n) & 1));
}

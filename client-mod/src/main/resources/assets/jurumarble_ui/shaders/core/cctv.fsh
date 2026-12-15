#version 330
#extension GL_ARB_separate_shader_objects : require

// 투명도는 안 봄: photon·Solas·Bliss 셰이더는 화면의 알파를 0으로 남겨서, 기본 방식으로 그리면 까맣게 사라짐
uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord0;
layout(location = 1) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

void main() {
    fragColor = vec4(texture(Sampler0, texCoord0).rgb * vertexColor.rgb, 1.0);
}

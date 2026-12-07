#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>

// 2x1 시계: [0] = 효과 시작 시각, [1] = 직전 프레임 시각 (틱*16 을 RGB 24bit 로)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float decodeT(vec4 c) {
    vec3 b = floor(c.rgb * 255.0 + 0.5);
    return (b.r * 65536.0 + b.g * 256.0 + b.b) / 16.0;
}

vec4 encodeT(float t) {
    float v = clamp(floor(t * 16.0 + 0.5), 0.0, 16777215.0);
    float r = floor(v / 65536.0);
    float g = floor(mod(v, 65536.0) / 256.0);
    float b = mod(v, 256.0);
    return vec4(r, g, b, 255.0) / 255.0;
}

void main() {
    float now = GameTime * 24000.0;
    vec4 s0 = texelFetch(InSampler, ivec2(0, 0), 0);
    vec4 s1 = texelFetch(InSampler, ivec2(1, 0), 0);
    float start = decodeT(s0);
    float gap = mod(now - decodeT(s1) + 24000.0, 24000.0);
    if (s0.a < 0.5 || gap > 10.0) start = now; // 새로 켜짐 (또는 한동안 꺼져 있었음)
    fragColor = gl_FragCoord.x < 1.0 ? encodeT(start) : encodeT(now);
}
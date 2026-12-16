#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 찍은 화면에서 쓸 것만 골라 둠. S.x: 0 = 색 + 조각 번호, 1 = 면의 방향 + 금까지 거리, 2 = 거리. S.y: 0 = 화면 그대로, 1 = 우주선만 (하늘·구름은 버림), 2 = 모드에 넣어 둔 그림에서 (TexC = 거리)
uniform sampler2D TexA;     // 색
uniform sampler2D TexB;     // 깊이 (그림이면 면의 방향)
uniform sampler2D TexC;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

vec3 at(ivec2 c, vec2 size) { return placeAt((vec2(c) + 0.5) / size, texelFetch(TexB, clamp(c, ivec2(0), ivec2(size) - 1), 0).r); }

// 가까운 두 조각의 거리 차이 = 금까지
vec2 split(vec3 q) {
    float a = 1e9, b = 1e9; int id = 0;
    for (int i = 0; i < PIECES; i++) {
        float d = length((q - piece(i) + 5.0 * (noise3(q * 0.16) - 0.5)) * vec3(1, 1.3, 1));
        if (d < a) { b = a; a = d; id = i; } else if (d < b) b = d;
    }
    return vec2(float(id + 1) / 32.0, clamp((b - a) / 12.0, 0.0, 1.0));
}

void main() {
    if (S.y > 1.5) {
        ivec2 n = textureSize(TexC, 0), g = ivec2(texCoord * vec2(n)); g.y = n.y - 1 - g.y;     // 그림은 위가 0
        vec4 far = texelFetch(TexC, g, 0);
        if (S.x > 1.5) { fragColor = far; return; }
        if (far.r > 0.99) { fragColor = vec4(0); return; }
        vec2 s = split(normalize(placeAt(texCoord, 0.01)) * unpackFar(far.rgb) + Cam.xyz);
        fragColor = S.x < 0.5 ? vec4(texelFetch(TexA, g, 0).rgb, s.x) : vec4(texelFetch(TexB, g, 0).rgb, s.y);
        return;
    }
    vec2 size = vec2(textureSize(TexB, 0));
    ivec2 c = ivec2(texCoord * size);
    float depth = texelFetch(TexB, c, 0).r;
    vec3 p = placeAt((vec2(c) + 0.5) / size, depth), q = p + Cam.xyz;
    bool ship = depth > 0.0 && (S.y < 0.5 || all(greaterThan(q, vec3(-16, -18, -8))) && all(lessThan(q, vec3(192, 34, 116))));
    if (!ship) { fragColor = S.x > 1.5 ? vec4(1) : vec4(0); return; }
    if (S.x > 1.5) { fragColor = vec4(packFar(length(p)), 1); return; }
    vec2 s = split(q);
    if (S.x < 0.5) { fragColor = vec4(texelFetch(TexA, c, 0).rgb, s.x); return; }
    vec3 l = p - at(c - ivec2(1, 0), size), r = at(c + ivec2(1, 0), size) - p, d = p - at(c - ivec2(0, 1), size), u = at(c + ivec2(0, 1), size) - p;
    vec3 n = normalize(cross(dot(l, l) < dot(r, r) ? l : r, dot(d, d) < dot(u, u) ? d : u));
    if (dot(n, p) > 0.0) n = -n;
    fragColor = vec4(n * 0.5 + 0.5, s.y);
}

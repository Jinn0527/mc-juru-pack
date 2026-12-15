#version 330
#extension GL_ARB_separate_shader_objects : require

// 신화 칭호 "만계지왕" 후처리: 화면 둘레가 달걀 노른자로 녹아내리다 금빛으로 터짐 (tools/minigame/make_king_fx.py)
// A = (노른자 경계 반지름(큰 값 = 안 보임), 출렁임, 흘러내림, 시간)
// B = (정적 어두움, 흑백, 번쩍, 금빛 파문 반지름(<0 끔))
// C = (금빛 소용돌이 세기, 소용돌이 회전, 확대, 튀는 방울)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform KingConfig {
    vec4 A;
    vec4 B;
    vec4 C;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

// 노른자 두께 (> 0 이면 노른자 안). q = 가운데 기준 좌표
float yolk(vec2 q) {
    float a = atan(q.y, q.x), d = length(q);
    float w = sin(a * 3.0 + A.w * 1.7) * 0.5 + sin(a * 5.0 - A.w * 2.3) * 0.3 + sin(a * 8.0 + A.w * 3.1) * 0.2;
    float h = d - (A.x + w * 0.07 * A.y);
    // 위쪽에서 흘러내리는 줄기: 칸마다 길이가 다르고 끝이 둥긂
    if (A.z > 0.0) {
        for (int k = -1; k <= 1; k++) {
            float c = floor(q.x * 7.0) + float(k);
            float cx = (c + 0.5 + (hash(vec2(c, 3.0)) - 0.5) * 0.5) / 7.0;
            float len = (0.10 + 0.34 * hash(vec2(c, 9.0))) * A.z + 0.02 * sin(A.w * 2.0 + c * 2.1);
            float r = 0.030 + 0.022 * hash(vec2(c, 5.0));
            float tip = 0.52 - len;
            vec2 v = vec2(q.x - cx, min(q.y - tip, 0.0));
            float drip = r - length(v);
            h = max(h, drip);
        }
    }
    return h;
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 q = (texCoord - 0.5) * vec2(aspect, 1.0);
    float d = length(q), a = atan(q.y, q.x);

    vec2 uv = 0.5 + (texCoord - 0.5) / max(C.z, 0.01);
    // 터질 때 파문이 화면을 밀어냄
    float ring = 0.0;
    if (B.w >= 0.0) {
        ring = exp(-pow((d - B.w) * 10.0, 2.0)) * (1.0 - smoothstep(0.7, 1.4, B.w));
        uv -= q / (d + 1e-4) / vec2(aspect, 1.0) * ring * 0.03;
    }

    float h = yolk(q);
    float e = 0.006;
    vec2 g = vec2(yolk(q + vec2(e, 0.0)) - h, yolk(q + vec2(0.0, e)) - h) / e;
    float inside = smoothstep(-0.004, 0.006, h);
    // 노른자 가장자리는 볼록 렌즈처럼 뒤가 휘어 보임
    float rim = inside * (1.0 - smoothstep(0.0, 0.10, h));
    vec3 col = texture(InSampler, clamp(uv - g * rim * 0.035 / vec2(aspect, 1.0), 0.001, 0.999)).rgb;

    float l = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, vec3(l), B.y);
    col *= 1.0 - B.x * (0.55 + 0.45 * smoothstep(0.1, 0.8, d));

    // 노른자 색: 얇은 곳은 밝은 노랑(뒤가 비침), 두꺼운 곳은 진한 주황 + 왼쪽 위 하이라이트
    float thick = smoothstep(0.0, 0.35, h);
    vec3 yc = mix(vec3(1.0, 0.80, 0.16), vec3(0.96, 0.48, 0.03), thick);
    vec3 n = normalize(vec3(-g * (1.0 - smoothstep(0.02, 0.12, h)), 0.75));
    float spec = pow(max(0.0, dot(n, normalize(vec3(-0.5, 0.7, 0.6)))), 22.0);
    yc = yc * (0.82 + 0.25 * dot(n, vec3(-0.4, 0.6, 0.7))) + vec3(1.0, 0.97, 0.85) * spec * 0.85;
    col = mix(col, yc, inside * mix(0.72, 0.97, thick));
    col *= 1.0 - 0.35 * smoothstep(-0.03, 0.0, h) * (1.0 - inside);   // 경계 그림자

    // 터진 뒤 튀어 나가는 노른자 방울
    if (C.w > 0.0) {
        for (int i = 0; i < 22; i++) {
            float fi = float(i);
            float da = fi * 2.39996 + hash(vec2(fi, 1.0));
            float rr = 0.25 + (1.0 - C.w) * (0.6 + 0.9 * hash(vec2(fi, 2.0)));
            float s = (0.012 + 0.03 * hash(vec2(fi, 4.0))) * C.w;
            float b = smoothstep(s, s * 0.75, length(q - vec2(cos(da), sin(da)) * rr));
            col = mix(col, vec3(1.0, 0.68, 0.08), b);
        }
    }
    // 금빛 소용돌이 (병아리 소용돌이와 같은 방향)
    if (C.x > 0.0) {
        float sp = sin(a * 5.0 + log(d + 0.05) * 7.0 - C.y);
        col += vec3(1.0, 0.76, 0.25) * smoothstep(0.35, 1.0, sp) * smoothstep(0.22, 0.75, d) * C.x * 0.55;
    }
    col += vec3(1.0, 0.82, 0.35) * ring * 0.8;
    col = mix(col, vec3(1.0, 0.93, 0.68), clamp(B.z, 0.0, 1.0));
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

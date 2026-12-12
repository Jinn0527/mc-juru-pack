#version 330
#extension GL_ARB_separate_shader_objects : require

// 컬링 결정적 순간 연출 (tools/sports/make_curl_fx.py)
// A = (만화경 섞기, 조각 수, 회전, 확대(1 = 그대로))
// B = (만화 집중선 세기, 집중선 안쪽 반지름, 집중선 씨앗, 망점 세기)
// C = (베기 벌어짐, 베기 각도, 번쩍, 색 빠짐)
// D = (빛줄기 세기, 빛줄기 위상, 가로 플레어, 반짝이)
// E = (색 r, g, b, 색 물들이기)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ShowConfig {
    vec4 A;
    vec4 B;
    vec4 C;
    vec4 D;
    vec4 E;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise1(float x) { float i = floor(x), f = fract(x); f = f * f * (3.0 - 2.0 * f); return mix(hash(vec2(i, 1.7)), hash(vec2(i + 1.0, 1.7)), f); }

vec3 tap(vec2 q, float aspect) { return texture(InSampler, clamp(0.5 + q / vec2(aspect, 1.0), 0.001, 0.999)).rgb; }

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 q0 = (texCoord - 0.5) * vec2(aspect, 1.0);
    vec2 q = q0 * (A.w > 0.0 ? A.w : 1.0);

    // ---- 베기: 비스듬한 선으로 화면이 갈라져 양쪽이 엇갈려 밀림, 틈은 팀 색
    float gap = 0.0;
    if (C.x > 0.0) {
        vec2 n = vec2(cos(C.y), sin(C.y));
        vec2 tg = vec2(-n.y, n.x);
        float sd = dot(q, n);
        float side = sign(sd);
        q -= tg * side * C.x * 0.09;
        gap = 1.0 - smoothstep(C.x * 0.018, C.x * 0.018 + 0.004, abs(sd));
    }

    vec3 col = tap(q, aspect);

    // ---- 만화경: 가운데를 중심으로 거울 조각
    if (A.x > 0.0) {
        float r = length(q);
        float a = atan(q.y, q.x) + A.z;
        float seg = 6.28318 / A.y;
        a = mod(a, seg);
        a = abs(a - seg * 0.5);
        vec2 qk = r * vec2(cos(a), sin(a)) * 0.9;
        col = mix(col, tap(qk, aspect), A.x);
    }

    float lum = dot(col, vec3(0.299, 0.587, 0.114));

    // ---- 망점 (만화 인쇄)
    if (B.w > 0.0) {
        float cell = 7.0;
        vec2 px = texCoord * OutSize;
        vec2 c = (floor(px / cell) + 0.5) * cell;
        float rr = length(px - c) / (cell * 0.5);
        float dotMask = step(rr, sqrt(1.0 - lum) * 1.1);
        col = mix(col, col * (1.0 - 0.75 * dotMask), B.w);
    }

    // ---- 만화 집중선: 가장자리에서 가운데로 찌르는 검은 선
    if (B.x > 0.0) {
        float r = length(q0);
        float a = atan(q0.y, q0.x);
        float lanes = 150.0;
        float id = floor(a / 6.28318 * lanes);
        float h = hash(vec2(id, B.z));
        float inner = B.y + h * 0.22;
        float w = fract(a / 6.28318 * lanes);
        float thin = 1.0 - smoothstep(0.0, 0.18 + 0.25 * h, abs(w - 0.5) * 2.0 * (0.4 + r));
        float on = step(0.45, h) * smoothstep(inner, inner + 0.12, r);
        col = mix(col, vec3(0.03), thin * on * B.x);
    }

    // ---- 빛줄기: 화면 위쪽 밖에서 내려오는 빛 기둥
    if (D.x > 0.0) {
        vec2 src = vec2(0.0, 0.75);
        vec2 v = q0 - src;
        float a = atan(v.x, -v.y);
        float ray = pow(noise1(a * 14.0 + D.y), 3.0) * 0.8 + pow(noise1(a * 31.0 - D.y * 1.7), 4.0) * 0.6;
        float fall = smoothstep(1.6, 0.2, length(v));
        col += mix(vec3(1.0, 0.95, 0.8), E.rgb, 0.45) * ray * fall * D.x * 0.55;
    }
    // ---- 가로 플레어 (아나모픽)
    if (D.z > 0.0) {
        float fl = exp(-abs(q0.y + 0.08) * 55.0) * exp(-abs(q0.x) * 1.4);
        col += mix(vec3(1.0), E.rgb, 0.5) * fl * D.z;
    }
    // ---- 반짝이: 칸마다 별이 깜빡
    if (D.w > 0.0) {
        vec2 g = texCoord * vec2(aspect, 1.0) * 11.0;
        vec2 id = floor(g);
        vec2 f = fract(g) - 0.5 - (vec2(hash(id), hash(id + 3.1)) - 0.5) * 0.6;
        float tw = max(0.0, sin(D.y * 6.0 + hash(id + 7.0) * 6.28)) * step(0.55, hash(id + 1.3));
        float star = (exp(-abs(f.x) * 60.0) * exp(-abs(f.y) * 9.0) + exp(-abs(f.y) * 60.0) * exp(-abs(f.x) * 9.0)) * tw;
        col += mix(vec3(1.0), E.rgb, 0.3) * star * D.w;
    }

    lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, lum * E.rgb * 1.5 + col * 0.2, E.w);
    col = mix(col, vec3(lum), C.w);
    col = mix(col, E.rgb * 1.3 + 0.2, gap);
    col = mix(col, vec3(1.0), clamp(C.z, 0.0, 1.0));
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require

// TNT 런 전용 후처리 (서버가 틱마다 값이 다른 프레임 json 을 갈아 끼움, tools/minigame/make_tnt_fx.py)
// A = (무너짐 진행 0~1, 블록 칸 크기 px, 가장자리만(0~1), 씨앗)
// B = (세로 잔상, 세로 늘림(1 = 그대로), 번쩍, 주황 물들이기)
// C = (고리 반지름, 고리 세기, 비네트, 흑백)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform TntConfig {
    vec4 A;
    vec4 B;
    vec4 C;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

vec3 samp(vec2 uv) {
    if (B.x <= 0.0) return texture(InSampler, uv).rgb;
    vec3 c = vec3(0.0);
    for (int i = 0; i < 8; i++) c += texture(InSampler, uv + vec2(0.0, B.x * 0.05 * (float(i) / 7.0 - 0.3))).rgb;
    return c / 8.0;
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = texCoord;
    if (B.y > 0.0) uv.y = 0.5 + (uv.y - 0.5) / B.y;

    // 화면이 블록 칸으로 쪼개져 아래로 우수수 떨어짐 (가장자리 칸이 먼저). 위 칸이 떨어져 내려와 이 자리를 덮을 수 있음
    float gap = 0.0, seam = 0.0;
    if (A.x > 0.0) {
        vec2 cs = vec2(A.y) / OutSize;
        vec2 cell = floor(uv / cs);
        bool hit = false;
        vec2 suv = uv;
        for (int k = 0; k < 6; k++) {
            vec2 c = cell + vec2(0.0, float(k));
            vec2 cc = (c + 0.5) * cs;
            float edge = min(min(cc.x, 1.0 - cc.x) * aspect, min(cc.y, 1.0 - cc.y));
            float delay = hash(c + A.w) * mix(0.75, 0.35, A.z) + mix(0.0, edge * 2.2, A.z);
            float t = max(0.0, A.x * 1.7 - delay);
            float drop = t * t * 1.3;
            float lo = c.y * cs.y - drop, hi = lo + cs.y;
            if (uv.y >= lo && uv.y < hi && c.y * cs.y < 1.0) {
                suv = vec2(uv.x, uv.y + drop);
                float fy = (uv.y - lo) / cs.y, fx = fract(uv.x / cs.x);
                seam = step(0.001, t) * (1.0 - smoothstep(0.0, 0.08, min(min(fx, 1.0 - fx), min(fy, 1.0 - fy))));
                hit = true;
                break;
            }
        }
        if (!hit) gap = 1.0;
        uv = suv;
    }

    vec3 col = samp(uv);
    if (gap > 0.0) {
        // 구멍: 아래 마그마가 비치는 듯 어두운 주황
        col = mix(vec3(0.02, 0.0, 0.0), vec3(0.45, 0.08, 0.0), 0.35 + 0.35 * hash(floor(texCoord * OutSize / A.y) + 9.0));
    }
    col *= 1.0 - seam * 0.55;

    // 주워 먹기 고리
    if (C.y > 0.0) {
        vec2 p = (texCoord - 0.5) * vec2(aspect, 1.0);
        float r = exp(-pow((length(p) - C.x) * 14.0, 2.0)) * C.y;
        col += vec3(1.0, 0.85, 0.35) * r;
    }

    float l = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, l * vec3(1.25, 0.72, 0.38), clamp(B.w, 0.0, 1.0));
    col = mix(col, vec3(l), clamp(C.w, 0.0, 1.0));
    float d = length((texCoord - 0.5) * vec2(aspect, 1.0));
    col *= 1.0 - C.z * smoothstep(0.3, 1.1, d);
    col = mix(col, vec3(1.0, 0.95, 0.85), clamp(B.z, 0.0, 1.0));
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

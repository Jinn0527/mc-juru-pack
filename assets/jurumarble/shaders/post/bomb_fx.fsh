#version 330
#extension GL_ARB_separate_shader_objects : require

// 폭탄 돌리기 전용 후처리 (서버가 틱마다 값이 다른 프레임 json 을 갈아 끼움, tools/minigame/make_bomb_fx.py)
// A = (하얀 번쩍, 충격파 반지름, 충격파 세기, -)
// B = (흔들림 x, 흔들림 y, 붉은 맥박 테두리, 터널 조임)
// C = (필름 타들어감 0~1, 잿빛 세피아, 필름 입자, 위상/씨앗)
// D = (색 갈라짐, 확대(1 = 그대로), 심장 박동 어두워짐, 불씨)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BombConfig {
    vec4 A;
    vec4 B;
    vec4 C;
    vec4 D;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) { s += a * noise(p); p *= 2.03; a *= 0.5; }
    return s;
}

vec3 samp(vec2 uv, vec2 dir) {
    if (D.x <= 0.0) return texture(InSampler, uv).rgb;
    return vec3(texture(InSampler, uv + dir * D.x).r, texture(InSampler, uv).g, texture(InSampler, uv - dir * D.x).b);
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = texCoord + B.xy;
    uv = 0.5 + (uv - 0.5) * (D.y > 0.0 ? D.y : 1.0);
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    float d = length(p);

    // 터널 조임: 가장자리가 안쪽으로 빨려 들어감 (폭탄 든 사람 시야가 좁아짐)
    if (B.w > 0.0) uv = 0.5 + (uv - 0.5) * (1.0 - B.w * 0.12 * d * d);

    // 충격파: 가운데에서 퍼지는 고리가 화면을 바깥으로 밀어냄
    float ring = 0.0;
    if (A.z > 0.0) {
        ring = exp(-pow((d - A.y) * 11.0, 2.0)) * A.z;
        uv -= (p / (d + 1e-4)) / vec2(aspect, 1.0) * ring * 0.035;
    }

    vec3 col = samp(uv, (uv - 0.5));
    // 충격파 고리의 열기 (주황 빛)
    col += vec3(1.0, 0.55, 0.15) * ring * 0.7;

    // 잿빛 세피아: 다 타고 남은 재 색
    float lum = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, lum * vec3(1.06, 0.86, 0.64) * 0.9, clamp(C.y, 0.0, 1.0));

    // 필름 입자
    if (C.z > 0.0) col += (hash(floor(texCoord * OutSize / 2.0) + C.w * 17.3) - 0.5) * 0.22 * C.z;

    // 필름 타들어감: 가장자리부터 구멍이 번지고, 구멍 테두리는 하얗게→주황으로 달아오름
    if (C.x > 0.0) {
        float e = length((texCoord - 0.5) * vec2(aspect / 1.6, 1.0)) * 1.25;
        float m = e + (fbm(texCoord * vec2(aspect, 1.0) * 3.2 + C.w * 0.05) - 0.5) * 0.55;
        float edge = 1.0 - C.x;
        float hole = smoothstep(edge, edge + 0.015, m);
        float glow = smoothstep(edge - 0.09, edge, m) * (1.0 - hole);
        col = mix(col, mix(vec3(1.0, 0.45, 0.08), vec3(1.0, 0.95, 0.75), glow * glow), glow);
        col = mix(col, vec3(0.03, 0.015, 0.0), hole);
    }

    // 불씨: 화면 아래에서 위로 떠오르는 주황 점
    if (D.w > 0.0) {
        vec2 g = vec2(texCoord.x * 70.0, texCoord.y * 40.0 + C.w * 0.9);
        vec2 cell = floor(g);
        float on = step(0.975, hash(cell));
        float dotv = smoothstep(0.35, 0.0, length(fract(g) - 0.5));
        col += vec3(1.0, 0.5, 0.1) * on * dotv * D.w * (0.6 + 0.4 * hash(cell + 3.0));
    }

    // 붉은 맥박 테두리
    if (B.z > 0.0) col = mix(col, vec3(0.65, 0.02, 0.0), smoothstep(0.28, 1.05, d) * clamp(B.z, 0.0, 1.0));
    // 심장 박동 어두워짐
    col *= 1.0 - D.z * smoothstep(0.1, 0.9, d);
    // 하얀 번쩍
    col = mix(col, vec3(1.0, 0.97, 0.9), clamp(A.x, 0.0, 1.0));
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

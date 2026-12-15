#version 330
#extension GL_ARB_separate_shader_objects : require

// 치킨게임 대박 연출 후처리 (서버가 틱마다 값이 다른 프레임 json 을 갈아 끼움, tools/minigame/make_chick_fx.py)
// A = (흔들림 px, 확대(1 = 그대로), 레터박스 0~1, 비네트)
// B = (금빛 물들이기, 햇살 줄기 세기, 햇살 회전(라디안), 반짝이)
// C = (번쩍, 집중선, 씨앗, 채도(1 = 그대로))
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ChickConfig {
    vec4 A;
    vec4 B;
    vec4 C;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

void main() {
    float aspect = OutSize.x / OutSize.y;
    // 흔들림 + 확대
    vec2 shake = (vec2(hash(vec2(C.z, 1.3)), hash(vec2(C.z, 7.1))) - 0.5) * 2.0 * A.x / OutSize;
    vec2 uv = 0.5 + (texCoord - 0.5) / max(A.y, 0.01) + shake;
    vec3 col = texture(InSampler, clamp(uv, 0.001, 0.999)).rgb;

    vec2 p = (texCoord - 0.5) * vec2(aspect, 1.0);
    float d = length(p);
    float ang = atan(p.y, p.x);

    // 채도
    float l = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(vec3(l), col, C.w);

    // 금빛
    col = mix(col, col * vec3(1.25, 1.05, 0.6) + vec3(0.06, 0.04, 0.0), clamp(B.x, 0.0, 1.0));

    // 햇살 줄기 (가운데에서 퍼지는 금빛, 화면 바깥쪽으로 갈수록 셈)
    if (B.y > 0.0) {
        float rays = pow(0.5 + 0.5 * cos(ang * 12.0 + B.z), 6.0);
        float fall = smoothstep(0.08, 0.6, d) * (1.0 - smoothstep(0.9, 1.4, d));
        col += vec3(1.0, 0.82, 0.3) * rays * fall * B.y * 0.55;
    }

    // 집중선 (가장자리 흰 줄)
    if (C.y > 0.0) {
        float lines = step(0.82, hash(vec2(floor(ang * 60.0), floor(C.z))));
        col = mix(col, vec3(1.0), lines * smoothstep(0.45, 0.95, d) * C.y);
    }

    // 반짝이 (깜빡이는 작은 별)
    if (B.w > 0.0) {
        vec2 cell = floor(texCoord * OutSize / 14.0);
        float h = hash(cell + floor(C.z * 0.5));
        vec2 f = fract(texCoord * OutSize / 14.0) - 0.5;
        float star = max(0.0, 1.0 - (abs(f.x) + abs(f.y)) * 4.0) * step(0.965, h);
        col += vec3(1.0, 0.95, 0.6) * star * B.w;
    }

    // 비네트 + 레터박스 + 번쩍
    col *= 1.0 - A.w * smoothstep(0.35, 1.1, d);
    float bar = 0.11 * clamp(A.z, 0.0, 1.0);
    if (texCoord.y < bar || texCoord.y > 1.0 - bar) col = vec3(0.0);
    col = mix(col, vec3(1.0, 0.98, 0.9), clamp(C.x, 0.0, 1.0));
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

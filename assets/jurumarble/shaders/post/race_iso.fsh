#version 330
#extension GL_ARB_separate_shader_objects : require

// 달리기 경주: 1등만 컬러 (tools/sports/make_race_fx.py race_iso)
// 화면 가운데 있는 1등과 같은 거리에 있는 것만 색이 남고 나머지는 흑백.
// 깊이 → 거리는 d ≈ near / (1 - depth) 라서, 가운데 깊이와의 비율만 보면 near 값을 몰라도 됨.
// K = (세기, 거리 비율 폭, 가운데 타원 반지름, 금빛 테두리)
uniform sampler2D InSampler;
uniform sampler2D DepthSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 DepthSize;
};

layout(std140) uniform IsoConfig {
    vec4 K;
};

layout(location = 0) out vec4 fragColor;

float far1(vec2 uv) { return max(1e-6, 1.0 - texture(DepthSampler, uv).r); }   // 거리에 비례

void main() {
    vec3 col = texture(InSampler, texCoord).rgb;
    float aspect = OutSize.x / OutSize.y;
    // 가운데 근처에서 제일 가까운 점 = 1등 몸
    float c = 1.0;
    for (int i = -2; i <= 2; i++)
        for (int j = -3; j <= 3; j++)
            c = min(c, far1(vec2(0.5, 0.5) + vec2(float(i) * 0.02 / aspect, float(j) * 0.03)));
    float ratio = far1(texCoord) / c;
    float keep = 1.0 - smoothstep(1.0 + K.y * 0.6, 1.0 + K.y, ratio);
    keep *= smoothstep(1.0 / (1.0 + K.y), 1.0 / (1.0 + K.y * 0.6), ratio);
    vec2 cc = (texCoord - 0.5) * vec2(aspect, 1.0);
    keep *= 1.0 - smoothstep(K.z * 0.8, K.z, length(cc * vec2(1.0, 0.8)));
    float l = dot(col, vec3(0.299, 0.587, 0.114));
    vec3 gray = vec3(l) * 0.8;
    vec3 pop = clamp(mix(vec3(l), col, 1.35) * 1.08, 0.0, 1.0);
    vec3 outc = mix(gray, pop, keep);
    // 가장자리 살짝 금빛 테 + 어둡게
    outc *= 1.0 - 0.35 * smoothstep(0.4, 0.95, length(cc));
    outc += vec3(1.0, 0.8, 0.3) * K.w * smoothstep(0.55, 1.0, length(cc)) * 0.4;
    fragColor = vec4(mix(col, outc, K.x), 1.0);
}

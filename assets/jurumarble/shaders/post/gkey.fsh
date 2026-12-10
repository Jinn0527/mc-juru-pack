#version 330
#extension GL_ARB_separate_shader_objects : require

// 황금열쇠 고르는 동안: 가장자리 금빛으로 어둡게 (Time < 0). 카드가 뒤집히는 순간: 금빛 번쩍 → 비네트도 같이 걷힘 (Time 0 → 1초)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

// 서버가 jurumarble:gkey/v (고르는 중) 또는 gkey/fNN (번쩍, 틱마다) 를 끼움
layout(std140) uniform GkeyConfig {
    float Time;
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 col = texture(InSampler, texCoord).rgb;
    float aspect = OutSize.x / OutSize.y;
    vec2 p = vec2((texCoord.x - 0.5) * aspect, texCoord.y - 0.5);
    float r = length(p);

    float fade = Time < 0.0 ? 1.0 : 1.0 - smoothstep(0.2, 1.0, Time);     // 번쩍인 뒤 비네트 걷힘
    float vig = smoothstep(0.3, 0.95, r) * 0.6 * fade;
    col = mix(col, col * vec3(0.55, 0.38, 0.12), vig);                   // 가장자리: 어둡고 금빛
    col += vec3(1.0, 0.8, 0.35) * 0.06 * fade * (1.0 - smoothstep(0.0, 0.6, r));   // 가운데 살짝 따뜻하게

    if (Time >= 0.0) {
        float flash = exp(-Time * 7.0);
        col = mix(col, vec3(1.0, 0.92, 0.6), flash * 0.75);
        // 가운데서 퍼지는 금빛 고리
        float ring = exp(-pow((r - Time * 1.4) * 14.0, 2.0)) * (1.0 - smoothstep(0.3, 0.9, Time));
        col += vec3(1.0, 0.8, 0.3) * ring * 0.5;
    }
    fragColor = vec4(col, 1.0);
}

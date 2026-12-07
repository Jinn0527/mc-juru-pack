#version 330
#extension GL_ARB_separate_shader_objects : require

// 라이어 게임 방: 어두운 뒷방 분위기 (램프 하나만 비추는 느낌)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform NoirConfig {
    float Strength;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float l = dot(c, vec3(0.299, 0.587, 0.114));
    c = mix(c, l * vec3(1.10, 0.95, 0.76), 0.55 * Strength);
    c = (c - 0.5) * (1.0 + 0.2 * Strength) + 0.5;
    vec2 d = (texCoord - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    float v = 1.0 - smoothstep(0.28, 0.95, length(d));
    c *= mix(1.0, v, 0.88 * Strength);
    c += (hash(floor(texCoord * OutSize * 0.5)) - 0.5) * 0.045 * Strength;
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}

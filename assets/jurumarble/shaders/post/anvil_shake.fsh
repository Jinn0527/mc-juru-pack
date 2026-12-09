#version 330
#extension GL_ARB_separate_shader_objects : require

// 모루 비 왕 모루 착지: 화면 흔들림 + 색 번짐 + 번쩍 (프레임마다 Offset/Flash 가 다른 json 을 서버가 바꿔 끼움)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ShakeConfig {
    vec4 Shake;   // xy = 화면 밀림, z = 번쩍
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 Offset = Shake.xy;
    float Flash = Shake.z;
    // 살짝 확대해서 흔들려도 화면 가장자리가 안 비게
    vec2 uv = (texCoord - 0.5) * 0.95 + 0.5 + Offset;
    vec2 split = Offset * 0.5;
    float r = texture(InSampler, uv + split).r;
    float g = texture(InSampler, uv).g;
    float b = texture(InSampler, uv - split).b;
    vec3 c = vec3(r, g, b);

    // 번쩍 (따뜻한 흰색) + 가장자리 어둡게
    c = mix(c, vec3(1.0, 0.92, 0.8), Flash * 0.55);
    vec2 d = (texCoord - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    float v = 1.0 - smoothstep(0.35, 1.0, length(d));
    c *= mix(1.0, v, clamp(length(Offset) * 12.0, 0.0, 0.6));
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}

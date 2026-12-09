#version 330
#extension GL_ARB_separate_shader_objects : require

// 양궁 조준: 활을 당길수록 살짝 확대 + 가장자리 어둡게 (서버가 당긴 정도에 맞는 프레임으로 갈아 끼움)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ZoomConfig {
    vec4 Zoom;   // x = 화면 비율(1=그대로, 작을수록 확대), y = 가장자리 어둡게
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 uv = (texCoord - 0.5) * Zoom.x + 0.5;
    vec3 c = texture(InSampler, uv).rgb;
    vec2 d = (texCoord - 0.5) * vec2(OutSize.x / OutSize.y, 1.0);
    c *= mix(1.0, 1.0 - smoothstep(0.35, 1.0, length(d)), Zoom.y);
    fragColor = vec4(c, 1.0);
}

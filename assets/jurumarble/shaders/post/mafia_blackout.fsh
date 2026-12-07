#version 330
#extension GL_ARB_separate_shader_objects : require

// 마피아 게임 밤: 화면을 완전히 까맣게 (소리만 들리게). GUI/타이틀은 이 뒤에 그려져서 보임
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;   // 샘플러가 최적화로 빠지지 않게 읽기만
    fragColor = vec4(c * 0.001, 1.0);
}

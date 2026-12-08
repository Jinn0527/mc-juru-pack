#version 330
#extension GL_ARB_separate_shader_objects : require

// 양궁 비행: 화살촉(화면 가운데)에서 뒤로 뻗는 속도선 + 가장자리 줌 블러
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

// 서버가 틱마다 Time(0~1, 반복)만 다른 post_effect(jurumarble:arrow_speed/fNN)로 갈아 끼움
layout(std140) uniform SpeedConfig {
    float Time;
};

layout(location = 0) out vec4 fragColor;

float hash(float n) { return fract(sin(n * 91.345) * 47453.5453); }

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 p = vec2((texCoord.x - 0.5) * aspect, texCoord.y - 0.5);
    float r = length(p);

    // 가장자리일수록 가운데 쪽으로 번지는 줌 블러
    vec2 toC = (vec2(0.5) - texCoord);
    float bs = 0.045 * smoothstep(0.15, 0.7, r);
    vec3 col = vec3(0.0);
    for (int i = 0; i < 6; i++) col += texture(InSampler, texCoord + toC * bs * float(i) / 5.0).rgb;
    col /= 6.0;

    // 방사형 속도선
    float a = atan(p.y, p.x);
    float N = 110.0;
    float u = (a / 6.2831853 + 0.5) * N;
    float id = floor(u);
    float fu = fract(u);
    float on = step(0.5, hash(id));
    float w = 0.05 + 0.12 * hash(id + 7.0);
    float line = 1.0 - smoothstep(w * 0.5, w, abs(fu - 0.5));
    float spd = 1.0 + floor(hash(id + 3.0) * 3.0);          // 정수라야 Time 0→1 에서 끊김 없이 반복
    float s = fract(r * 1.1 - Time * spd + hash(id + 11.0));
    float seg = smoothstep(0.0, 0.12, s) * (1.0 - smoothstep(0.35, 0.65, s));
    float mask = smoothstep(0.16, 0.5, r);
    float k = on * line * seg * mask;
    col = mix(col, vec3(1.0), k * 0.6);

    col *= 1.0 - 0.3 * smoothstep(0.55, 1.0, r);
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require

// 양궁 X-TEN 연출 (서버가 틱마다 값이 다른 프레임 json 을 갈아 끼움)
// A = (줌 블러, 색 번짐, 채도 빼기(음수면 채도 올림), 레터박스 두께)
// B = (번쩍, 충격파 반지름, 충격파 세기, 빛줄기)
// C = (흔들림 x, 흔들림 y, 색보정(+금빛 / -푸른빛), 빛줄기 회전)
// D = (확대(1=그대로, 작을수록 확대), 터널 시야(0=없음 ~ 1=거의 닫힘), -, -)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform XtenConfig {
    vec4 A;
    vec4 B;
    vec4 C;
    vec4 D;
};

layout(location = 0) out vec4 fragColor;

vec3 grab(vec2 uv, vec2 split) {
    return vec3(texture(InSampler, uv + split).r, texture(InSampler, uv).g, texture(InSampler, uv - split).b);
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = (texCoord - 0.5) * 0.95 * D.x + 0.5 + C.xy;
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    float d = length(p);
    vec2 dir = d > 1e-4 ? p / d : vec2(0.0);
    vec2 sdir = dir * vec2(1.0 / aspect, 1.0);

    // 충격파: 반지름 B.y 근처 고리에서 화면이 밖으로 밀림
    float ring = exp(-pow((d - B.y) * 12.0, 2.0)) * step(0.001, B.z);
    uv -= sdir * ring * B.z;

    // 가운데로 빨려드는 줌 블러 + 색 번짐
    vec2 toC = uv - 0.5;
    vec3 col = vec3(0.0);
    for (int i = 0; i < 12; i++) {
        float s = 1.0 - A.x * float(i) / 11.0;
        col += grab(0.5 + toC * s, sdir * A.y * (0.4 + d));
    }
    col /= 12.0;

    // 충격파 고리 빛
    col += vec3(1.0, 0.82, 0.45) * ring * B.z * 7.0;

    // 색보정
    float l = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, vec3(l), A.z);
    if (C.z > 0.0) col = mix(col, l * vec3(1.45, 1.08, 0.5) + vec3(0.05, 0.03, 0.0), C.z);
    else col = mix(col, l * vec3(0.65, 0.88, 1.3), -C.z);

    // 가운데에서 뻗는 금빛 빛줄기
    float ang = atan(p.y, p.x);
    float rays = pow(abs(sin(ang * 9.0 + C.w)), 16.0) * 0.55 + pow(abs(sin(ang * 5.0 - C.w * 1.6)), 28.0);
    rays *= smoothstep(0.02, 0.2, d) * exp(-d * 1.4);
    col += vec3(1.0, 0.76, 0.3) * rays * B.w;
    col += vec3(1.0, 0.9, 0.6) * exp(-d * d * 25.0) * B.w * 0.5;

    // 번쩍
    col = mix(col, vec3(1.0, 0.97, 0.9), clamp(B.x, 0.0, 1.0));

    // 터널 시야: 가운데만 남기고 바깥은 어둡고 흐리게
    if (D.y > 0.0) {
        vec2 q = (texCoord - 0.5) * vec2(aspect, 1.0);
        float rr = mix(1.4, 0.28, D.y);
        float m = smoothstep(rr, rr - 0.3, length(q));
        col = mix(col * 0.06, col, m);
    }

    // 비네트
    col *= mix(1.0, 1.0 - smoothstep(0.45, 1.15, d), 0.6);

    // 영화 레터박스
    if (abs(texCoord.y - 0.5) > 0.5 - A.w) col = vec3(0.0);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

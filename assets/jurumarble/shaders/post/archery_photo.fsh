#version 330
#extension GL_ARB_separate_shader_objects : require

// 텐 확정 샷 클로즈업: 화살촉으로 확 당겨지는 줌 블러 → 셔터 플래시 → 사진처럼 (가운데만 선명, 가장자리 흐림, 필름 톤, AF 초점 표시)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

// Time = 효과 시작 후 초. 서버가 틱마다 jurumarble:archery_photo/pNN 으로 갈아 끼움
layout(std140) uniform PhotoConfig {
    float Time;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }

void main() {
    float t = Time;
    float aspect = OutSize.x / OutSize.y;
    vec2 p = vec2((texCoord.x - 0.5) * aspect, texCoord.y - 0.5);
    float r = length(p);
    vec2 toC = vec2(0.5) - texCoord;

    // 1) 줌인 블러 (처음에 세게, 금방 멈춤) + 2) 가장자리 흐림 (피사계 심도)
    float zoom = 0.14 * exp(-t * 7.0);
    float dof = 0.006 * smoothstep(0.12, 0.55, r) * smoothstep(0.05, 0.3, t);
    vec3 col = vec3(0.0);
    float n = 0.0;
    for (int i = 0; i < 8; i++) {
        float fi = float(i);
        vec2 off = toC * zoom * fi / 7.0;
        float ang = fi * 2.39996;
        off += vec2(cos(ang), sin(ang)) * dof * sqrt((fi + 0.5) / 8.0) * vec2(1.0 / aspect, 1.0);
        col += texture(InSampler, texCoord + off).rgb;
        n += 1.0;
    }
    col /= n;

    // 3) 사진 톤: 대비 조금, 채도 살짝 빼고 따뜻하게
    float g = smoothstep(0.05, 0.35, t);
    float l = dot(col, vec3(0.299, 0.587, 0.114));
    vec3 graded = mix(vec3(l), col, 0.82) * vec3(1.06, 1.0, 0.9);
    graded = (graded - 0.5) * 1.15 + 0.5;
    col = mix(col, graded, g);
    col *= 1.0 - 0.45 * g * smoothstep(0.35, 0.95, r);
    col += (hash(floor(texCoord * OutSize * 0.5) + floor(t * 20.0)) - 0.5) * 0.05 * g;

    // 4) AF 초점 표시: 가운데 네 귀퉁이 꺾쇠가 크게 있다가 조여 들며 고정
    float sz = mix(0.22, 0.09, smoothstep(0.0, 0.35, t));
    vec2 q = abs(p);
    float th = 0.0022, len = sz * 0.35;
    float corner = 0.0;
    corner += step(abs(q.x - sz), th) * step(sz - len, q.y) * step(q.y, sz + th);
    corner += step(abs(q.y - sz), th) * step(sz - len, q.x) * step(q.x, sz + th);
    float lock = smoothstep(0.3, 0.38, t);
    vec3 bracket = mix(vec3(1.0), vec3(0.35, 1.0, 0.45), lock);
    col = mix(col, bracket, clamp(corner, 0.0, 1.0) * 0.9);

    // 5) 셔터 플래시 (초점 잡히는 순간 한 번 번쩍)
    float flash = exp(-max(0.0, t - 0.38) * 14.0) * step(0.38, t);
    col = mix(col, vec3(1.0), flash * 0.9);

    // 6) 위아래 검은 띠 (카메라 화면 느낌)
    float bar = 0.07 * smoothstep(0.0, 0.25, t);
    if (texCoord.y < bar || texCoord.y > 1.0 - bar) col = vec3(0.0);

    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require

// 컬링 마지막 스톤 투구 연출 (tools/sports/make_curl_fx.py)
// A = (듀오톤 섞기, 색 단계(0 = 끔), 필름 입자, 확대(1 = 그대로))
// B = (방향 흐림 세기, 흐림 각도, 선명한 가운데 반지름, 비네트)
// C = (셔터 닫힘 0~1, 날개 회전, 색 빠짐, 번쩍)
// D = (팀 색 r, g, b, 차가운 색)
// E = (입자 씨앗, 터널 흐림 세기, 터널 반지름(이 안은 선명), 바깥 색 빠짐)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform DelConfig {
    vec4 A;
    vec4 B;
    vec4 C;
    vec4 D;
    vec4 E;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 q = (texCoord - 0.5) * vec2(aspect, 1.0);
    float d = length(q);
    vec2 uv = 0.5 + (texCoord - 0.5) * (A.w > 0.0 ? A.w : 1.0);

    // ---- 방향 흐림: 가운데(스톤)는 선명, 바깥은 움직이는 방향으로 쭉 끌림
    vec3 col;
    if (B.x > 0.0) {
        float m = smoothstep(B.z, B.z + 0.25, d);
        vec2 dir = vec2(cos(B.y), sin(B.y)) * B.x * m;
        col = vec3(0.0);
        float wsum = 0.0;
        for (int i = 0; i < 12; i++) {
            float f = float(i) / 11.0;
            float w = 1.0 - f * 0.6;
            col += texture(InSampler, uv - dir * f).rgb * w;
            wsum += w;
        }
        col /= wsum;
    } else if (E.y > 0.0) {
        // 터널 시야: 가운데만 또렷, 바깥은 가운데로 빨려 들며 흐려짐
        float m = smoothstep(E.z, E.z + 0.35, d);
        col = vec3(0.0);
        for (int i = 0; i < 12; i++) col += texture(InSampler, uv + (0.5 - uv) * E.y * m * float(i) / 11.0).rgb;
        col /= 12.0;
        float l0 = dot(col, vec3(0.299, 0.587, 0.114));
        col = mix(col, vec3(l0), m * E.w);
    } else {
        col = texture(InSampler, uv).rgb;
    }

    float lum = dot(col, vec3(0.299, 0.587, 0.114));

    // ---- 듀오톤 포스터: 어두운 곳 = 먹색, 밝은 곳 = 팀 색 (단계로 끊음)
    if (A.x > 0.0) {
        float l2 = lum;
        if (A.y > 0.5) l2 = floor(l2 * A.y + 0.5) / A.y;
        vec3 duo = mix(vec3(0.03, 0.03, 0.06), D.rgb * 0.95, smoothstep(0.18, 0.92, l2));
        duo = mix(duo, vec3(1.0, 0.97, 0.92), smoothstep(0.82, 1.0, l2) * 0.6);
        col = mix(col, duo, A.x);
    }

    // ---- 색 빠짐 + 차가운 색
    col = mix(col, vec3(lum), C.z);
    col = mix(col, lum * vec3(0.7, 0.88, 1.18), D.w);

    // ---- 필름 입자
    if (A.z > 0.0) col += (hash(floor(texCoord * OutSize / 2.0) + E.x * 17.0) - 0.5) * A.z;

    col *= 1.0 - B.w * smoothstep(0.35, 1.1, d);

    // ---- 카메라 셔터: 여섯 날개가 조였다 열림 (찰칵)
    if (C.x > 0.0) {
        float R = (1.0 - C.x) * 1.15;
        float hexd = 0.0;
        for (int k = 0; k < 6; k++) {
            float a = C.y + float(k) * 1.0472;
            hexd = max(hexd, dot(q, vec2(cos(a), sin(a))));
        }
        float inside = 1.0 - smoothstep(R * 0.866, R * 0.866 + 0.004, hexd);
        // 날개는 짙은 회색 + 날개마다 살짝 다른 밝기
        float ang = atan(q.y, q.x) - C.y;
        float blade = 0.07 + 0.05 * hash(vec2(floor(ang / 1.0472 + 6.0), 3.0));
        col = mix(vec3(blade), col, inside);
    }

    col = mix(col, vec3(1.0), clamp(C.w, 0.0, 1.0));
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

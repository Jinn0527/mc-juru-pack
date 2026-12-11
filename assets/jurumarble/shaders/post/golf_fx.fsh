#version 330
#extension GL_ARB_separate_shader_objects : require

// 미니골프 전용 후처리 (서버가 틱마다 값이 다른 프레임 json 을 갈아 끼움, tools/sports/make_sports.py)
// A = (꽃가루 양, 꽃가루 시간, 햇살, 빛 번짐)
// B = (물결 세기, 물결 반지름, 물빛, 렌즈 물방울)
// C = (틸트시프트 흐림, 초점 높이 0~1, 비네트, 확대 1=그대로)
// D = (출렁임, 출렁임 위상, 빨간 테두리, 번쩍)
// E = (흑백, 비, 비 시간, -)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform GolfConfig {
    vec4 A;
    vec4 B;
    vec4 C;
    vec4 D;
    vec4 E;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

vec3 confettiColor(float h) {
    if (h < 0.2) return vec3(1.0, 0.27, 0.32);
    if (h < 0.4) return vec3(1.0, 0.84, 0.2);
    if (h < 0.6) return vec3(0.32, 0.88, 0.42);
    if (h < 0.8) return vec3(0.3, 0.62, 1.0);
    return vec3(1.0, 0.52, 0.92);
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = (texCoord - 0.5) * C.w + 0.5;

    // 아깝다: 화면이 출렁
    uv.x += sin(uv.y * 24.0 + D.y) * D.x;
    uv.y += cos(uv.x * 18.0 + D.y * 1.3) * D.x * 0.5;

    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    float d = length(p);
    vec2 dir = d > 1e-4 ? p / d : vec2(0.0);

    // 물에 빠짐: 가운데에서 퍼지는 물결
    if (B.x > 0.0) {
        float w = sin((d - B.y) * 55.0) * exp(-pow((d - B.y) * 4.5, 2.0));
        uv += dir / vec2(aspect, 1.0) * w * B.x * 0.018;
    }

    // 렌즈에 맺힌 물방울 (자리 고정)
    float dropLight = 0.0;
    if (B.w > 0.0) {
        vec2 g = vec2(10.0, 6.0);
        vec2 q = texCoord * g;
        vec2 id = floor(q);
        vec2 f = fract(q) - 0.5;
        float h = hash(id + 3.7);
        if (h < 0.55 * B.w) {
            vec2 c = (vec2(hash(id + 1.1), hash(id + 2.2)) - 0.5) * 0.5;
            float r = 0.12 + 0.18 * hash(id + 9.3);
            vec2 lp = (f - c) * vec2(aspect * g.y / g.x, 1.0);
            float m = smoothstep(r, r * 0.8, length(lp));
            uv -= lp / g * 0.9 * m;
            dropLight += m * smoothstep(0.0, r, -lp.y + lp.x * 0.3) * 0.35;
        }
    }

    // 틸트시프트: 초점 띠 밖은 흐리게 (미니어처처럼)
    float blur = C.x * smoothstep(0.06, 0.42, abs(texCoord.y - C.y));
    vec3 col = texture(InSampler, uv).rgb;
    if (blur > 0.0) {
        vec3 acc = col;
        for (int i = 0; i < 12; i++) {
            float a = float(i) * 0.5236;
            float rr = blur * (0.5 + 0.5 * float(i % 3) / 2.0);
            acc += texture(InSampler, uv + vec2(cos(a), sin(a)) * rr / vec2(aspect, 1.0)).rgb;
        }
        col = acc / 13.0;
    }

    // 빛 번짐 (밝은 곳이 따뜻하게 퍼짐)
    if (A.w > 0.0) {
        vec3 b = vec3(0.0);
        for (int i = 0; i < 8; i++) {
            float a = float(i) * 0.785;
            b += texture(InSampler, uv + vec2(cos(a), sin(a)) * 0.018).rgb;
        }
        b /= 8.0;
        col += max(b - 0.55, 0.0) * vec3(1.3, 1.05, 0.7) * A.w * 2.2;
        col = mix(col, col * vec3(1.08, 1.02, 0.88), A.w * 0.5);
    }

    // 물빛
    float l = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, l * vec3(0.55, 0.85, 1.25) + vec3(0.0, 0.03, 0.08), B.z);
    col += vec3(0.9, 0.97, 1.0) * dropLight;

    // 햇살: 가운데에서 초록·노랑 줄무늬 빛이 돔
    float ang = atan(p.y, p.x);
    if (A.z > 0.0) {
        float s = fract((ang + A.y * 0.35) / 6.28318 * 14.0);
        float ray = smoothstep(0.35, 0.5, s) * smoothstep(0.65, 0.5, s);
        vec3 rc = mod(floor((ang + A.y * 0.35) / 6.28318 * 14.0), 2.0) < 1.0 ? vec3(1.0, 0.92, 0.35) : vec3(0.55, 1.0, 0.45);
        col += rc * ray * A.z * 0.32 * smoothstep(0.04, 0.5, d) * (1.2 - d);
        col += vec3(1.0, 0.95, 0.7) * exp(-d * d * 18.0) * A.z * 0.35;
    }

    // 꽃가루: 알록달록 종이가 빙글빙글 떨어짐 (세 겹)
    if (A.x > 0.0) {
        for (int L = 0; L < 3; L++) {
            vec2 g = vec2(16.0, 9.0) * (1.0 + float(L) * 0.4);
            vec2 q = texCoord * g;
            q.y += A.y * (1.1 + 0.45 * float(L)) * g.y * 0.14;
            q.x += sin(A.y * 1.7 + float(L)) * 0.35;
            vec2 id = floor(q);
            vec2 f = fract(q) - 0.5;
            float h = hash(id + float(L) * 17.0);
            if (h < A.x * 0.55) {
                float rot = h * 40.0 + A.y * (3.0 + h * 5.0);
                mat2 R = mat2(cos(rot), -sin(rot), sin(rot), cos(rot));
                vec2 o = vec2(hash(id + 1.3), hash(id + 2.7)) - 0.5;
                vec2 lp = R * (f - o * 0.5);
                float flip = abs(cos(A.y * 6.0 + h * 20.0));
                float box = step(abs(lp.x), 0.15 * flip + 0.03) * step(abs(lp.y), 0.07);
                col = mix(col, confettiColor(hash(id + 5.1)) * (0.7 + 0.3 * flip), box * 0.95);
            }
        }
    }

    // 비: 비스듬한 빗줄기
    if (E.y > 0.0) {
        vec2 q = vec2(texCoord.x * 70.0 + texCoord.y * 8.0, texCoord.y * 3.0 + E.z * 9.0);
        vec2 id = floor(q);
        float h = hash(vec2(id.x, 0.0));
        float y = fract(q.y + h * 7.0);
        float streak = smoothstep(0.0, 0.03, y) * smoothstep(0.22, 0.0, y) * step(0.6, h) * smoothstep(0.5, 0.0, abs(fract(q.x) - 0.5) * 2.0 - 0.3);
        col = mix(col, vec3(0.75, 0.82, 0.9), streak * 0.45 * E.y);
    }

    col = mix(col, vec3(dot(col, vec3(0.299, 0.587, 0.114))), E.x);
    col = mix(col, vec3(0.85, 0.08, 0.1), D.z * smoothstep(0.55, 1.15, d) * 0.65);
    col *= 1.0 - C.z * smoothstep(0.35, 1.2, d);
    col = mix(col, vec3(1.0, 0.98, 0.92), clamp(D.w, 0.0, 1.0));
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

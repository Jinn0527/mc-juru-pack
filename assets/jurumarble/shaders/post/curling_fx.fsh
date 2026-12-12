#version 330
#extension GL_ARB_separate_shader_objects : require

// 컬링 전용 후처리 (서버가 틱마다 값이 다른 프레임 json 을 갈아 끼움, tools/sports/make_sports.py)
// A = (서리: 가장자리부터 얼어붙음 0~1, 금 반지름, 금 세기, 번쩍)
// B = (흔들림 x, 흔들림 y, 차가운 색, 하우스 고리 물결 세기)
// C = (물결 반지름, 금 모양 씨앗, 비네트, 흑백)
// D = (줌 블러, 확대(1 = 그대로, 작을수록 당김), 속도선, 속도선 위상)
// E = (서리 테두리 빛, 빨간 경고, 색 번짐(RGB 분리), 주변 흐림(가운데만 선명))
// F = (레터박스 높이, 스포트라이트, 팀색 와이프 위치(<0 끔), 팀색 물들이기)
// G = (팀색 r, g, b, 심장 박동 어두워짐)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform CurlConfig {
    vec4 A;
    vec4 B;
    vec4 C;
    vec4 D;
    vec4 E;
    vec4 F;
    vec4 G;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

float fbm(vec2 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 5; i++) { s += a * noise(p); p *= 2.03; a *= 0.5; }
    return s;
}

// 색 번짐: 빨강·파랑을 가운데 기준 바깥/안쪽으로 살짝 밀어서 읽음
vec3 samp(vec2 uv) {
    if (E.z <= 0.0) return texture(InSampler, uv).rgb;
    vec2 dir = uv - 0.5;
    return vec3(texture(InSampler, uv + dir * E.z).r, texture(InSampler, uv).g, texture(InSampler, uv - dir * E.z).b);
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = texCoord + B.xy;
    uv = 0.5 + (uv - 0.5) * (D.y > 0.0 ? D.y : 1.0);   // 확대
    vec2 p = (uv - 0.5) * vec2(aspect, 1.0);
    float d = length(p);
    float ang = atan(p.y, p.x);

    // ---- 얼음 금: 가운데에서 지그재그로 뻗는 9갈래 + 끊긴 고리, 금 근처는 빛이 꺾임
    float crack = 0.0;
    vec2 bend = vec2(0.0);
    if (A.z > 0.0) {
        for (int k = 0; k < 9; k++) {
            float base = hash(vec2(float(k), C.y)) * 6.28318;
            float wig = (noise(vec2(d * 9.0, float(k) * 3.1 + C.y)) - 0.5) * 0.9 + (noise(vec2(d * 34.0, float(k) * 7.7)) - 0.5) * 0.22;
            float a = base + wig;
            float sd = mod(ang - a + 3.14159, 6.28318) - 3.14159;
            float w = abs(sd) * d;
            float on = step(d, A.y) * smoothstep(0.0, 0.04, d);
            crack = max(crack, smoothstep(0.0035, 0.0, w) * on);
            bend += vec2(-sin(a), cos(a)) * sign(sd) * smoothstep(0.025, 0.0, w) * on;
        }
        float ring = smoothstep(0.004, 0.0, abs(d - A.y * 0.55)) * step(0.55, noise(vec2(ang * 3.0, C.y + 4.0)));
        crack = max(crack, ring * 0.8 * step(0.1, A.y));
    }
    vec2 suv = uv + bend * 0.007 * A.z / vec2(aspect, 1.0);

    // ---- 하우스 고리 물결: 가운데에서 세 겹 고리가 퍼지며 화면을 밀어냄
    float rip = 0.0;
    if (B.w > 0.0) {
        for (int i = 0; i < 3; i++) {
            float r = C.x - float(i) * 0.17;
            rip += exp(-pow((d - r) * 15.0, 2.0)) * step(0.0, r);
        }
        suv -= (p / (d + 1e-4)) / vec2(aspect, 1.0) * rip * 0.014 * B.w;
    }

    // ---- 읽기: 줌 블러(가운데로 빨려듦) / 주변 흐림(가운데만 선명) / 서리 뿌옇게
    float e = length(texCoord - 0.5) * 1.414;
    float fr = fbm(texCoord * vec2(aspect, 1.0) * 6.0);
    float frost = A.x > 0.0 ? smoothstep(1.0 - A.x, 1.0 - A.x + 0.22, e + (fr - 0.5) * 0.4) : 0.0;
    vec3 col;
    if (D.x > 0.0) {
        col = vec3(0.0);
        vec2 toC = (0.5 - suv);
        for (int i = 0; i < 10; i++) col += samp(suv + toC * D.x * float(i) / 9.0);
        col /= 10.0;
    } else if (E.w > 0.0) {
        float r = 0.009 * E.w * smoothstep(0.12, 0.6, d);
        col = samp(suv) * 2.0;
        for (int i = 0; i < 8; i++) {
            float a = float(i) * 0.785398;
            col += samp(suv + vec2(cos(a), sin(a)) * r / vec2(aspect, 1.0));
        }
        col /= 10.0;
    } else {
        float rad = 0.006 * frost;
        col = samp(suv);
        if (rad > 0.0) {
            col += samp(suv + vec2(rad, 0.0)) + samp(suv - vec2(rad, 0.0)) + samp(suv + vec2(0.0, rad)) + samp(suv - vec2(0.0, rad));
            col /= 5.0;
        }
    }
    float crystal = fbm(texCoord * vec2(aspect, 1.0) * 38.0);
    float spark = step(0.86, hash(floor(texCoord * OutSize / 3.0))) * frost;
    col = mix(col, vec3(0.82, 0.92, 1.0) * (0.72 + 0.4 * crystal), frost * 0.82);
    col += vec3(1.0) * spark * 0.5;

    float l = dot(col, vec3(0.299, 0.587, 0.114));
    // 차가운 색
    col = mix(col, l * vec3(0.68, 0.9, 1.28), clamp(B.z, 0.0, 1.0));
    // 금: 하얗게 빛나는 선 + 바로 옆은 살짝 어둡게
    col = mix(col, col * 0.55, smoothstep(0.0, 1.0, length(bend)) * A.z * 0.6);
    col = mix(col, vec3(0.92, 0.98, 1.0), crack * A.z);
    // 물결 고리 빛 (금빛 + 하늘빛, 팀색이 있으면 섞음)
    vec3 ringCol = vec3(1.0, 0.82, 0.38) * 0.75 + vec3(0.35, 0.8, 1.0) * 0.3;
    ringCol = mix(ringCol, G.rgb * 1.1, F.w * 0.6);
    col += ringCol * rip * B.w;

    // ---- 속도선: 화면 가장자리에서 가운데로 흐르는 하얀 줄
    if (D.z > 0.0) {
        float lane = floor(ang / 6.28318 * 70.0);
        float on = step(0.6, hash(vec2(lane, floor(D.w))));
        float flow = fract(d * 3.0 + D.w * 0.37 + hash(vec2(lane, 7.0)));
        float streak = on * smoothstep(0.38, 0.95, d) * smoothstep(0.0, 0.25, flow) * (1.0 - smoothstep(0.6, 1.0, flow));
        col = mix(col, vec3(0.95, 0.98, 1.0), streak * 0.75 * D.z);
    }
    // ---- 서리 테두리 빛 (붓질 세기)
    if (E.x > 0.0) {
        float rim = smoothstep(0.62, 1.05, e + (fr - 0.5) * 0.25);
        col += vec3(0.75, 0.9, 1.0) * rim * E.x * (0.45 + 0.4 * crystal);
    }
    // ---- 빨간 경고 테두리 (상대 팀 방해)
    if (E.y > 0.0) col = mix(col, vec3(1.0, 0.12, 0.08), smoothstep(0.5, 1.15, d) * E.y * 0.6);

    // ---- 팀색 물들이기 (승리)
    if (F.w > 0.0) {
        float lum = dot(col, vec3(0.299, 0.587, 0.114));
        col = mix(col, lum * G.rgb * 1.6 + col * 0.25, F.w * 0.55);
    }
    // ---- 팀색 와이프: 비스듬한 빛 띠가 화면을 쓸고 지나감 (지나간 쪽은 살짝 물듦)
    if (F.z >= 0.0) {
        float x = texCoord.x + (texCoord.y - 0.5) * 0.35;
        float band = exp(-pow((x - F.z) * 6.0, 2.0));
        float behind = (1.0 - smoothstep(F.z - 0.5, F.z, x)) * (1.0 - smoothstep(0.9, 1.4, F.z));
        col = mix(col, col * 0.6 + G.rgb * 0.7, behind * 0.25);
        col += G.rgb * band * 1.2;
    }

    col = mix(col, vec3(dot(col, vec3(0.299, 0.587, 0.114))), C.w);
    col *= 1.0 - C.z * smoothstep(0.35, 1.15, d);
    col *= 1.0 - G.w * smoothstep(0.15, 0.95, d);                       // 심장 박동
    if (F.y > 0.0) col *= 1.0 - F.y * 0.8 * smoothstep(0.32, 0.6, d);   // 스포트라이트
    col = mix(col, vec3(0.9, 0.97, 1.0), clamp(A.w, 0.0, 1.0));
    if (F.x > 0.0 && (texCoord.y < F.x || texCoord.y > 1.0 - F.x)) col = vec3(0.0);   // 레터박스
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

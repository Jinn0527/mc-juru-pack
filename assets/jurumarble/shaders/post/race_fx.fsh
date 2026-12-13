#version 330
#extension GL_ARB_separate_shader_objects : require

// 달리기 경주 연출 (tools/sports/make_race_fx.py)
// A = (흔들 x, 흔들 y, 확대(1 = 그대로), 번쩍)
// B = (색 반전, RGB 갈라짐, 레인 띠 어긋남, 띠 위상)
// C = (위에서 드리우는 그림자, 사진 판독(세피아+슬릿), 슬릿 위치(<0 끔), 화면 돌기(라디안))
// D = (좌우 바꾸기 0~1, 겹쳐 보임, 물결, 눈꺼풀 0~1)
// E = (색 r, g, b, 물들이기)
// F = (컷인 띠 어둡기, 금빛 선 그어짐 0~1, 띠 기울기, 띠 반높이)
// G = (만화 집중선, 집중선 위상, 모자이크 칸 크기 px(0 끔), 망점 만화)
// H = (열화상, 미니어처(틸트시프트), 심장박동, TV 중계(주사선·휘어짐))
// I = (잔상 블러, 블러 방향 x, 블러 방향 y, TV 위상)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform RaceConfig {
    vec4 A;
    vec4 B;
    vec4 C;
    vec4 D;
    vec4 E;
    vec4 F;
    vec4 G;
    vec4 H;
    vec4 I;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

vec3 tap(vec2 uv) { return texture(InSampler, clamp(uv, 0.001, 0.999)).rgb; }
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }

// 열화상 색 (차가움 → 뜨거움)
vec3 heat(float x) {
    x = clamp(x, 0.0, 1.0);
    vec3 c = mix(vec3(0.02, 0.0, 0.12), vec3(0.15, 0.1, 0.85), smoothstep(0.0, 0.25, x));
    c = mix(c, vec3(0.75, 0.05, 0.6), smoothstep(0.25, 0.5, x));
    c = mix(c, vec3(1.0, 0.35, 0.0), smoothstep(0.5, 0.72, x));
    c = mix(c, vec3(1.0, 0.95, 0.2), smoothstep(0.72, 0.9, x));
    return mix(c, vec3(1.0), smoothstep(0.9, 1.0, x));
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = texCoord;

    // ---- 화면 돌기 + 확대 + 흔들기 (가운데 기준)
    vec2 q = (uv - 0.5) * vec2(aspect, 1.0);
    float r = C.w;
    q = mat2(cos(r), -sin(r), sin(r), cos(r)) * q;
    q *= (A.z > 0.0 ? A.z : 1.0);
    uv = 0.5 + q / vec2(aspect, 1.0) + A.xy;

    // ---- TV 중계: 브라운관처럼 가장자리가 볼록하게 휨
    float tvOut = 0.0;
    if (H.w > 0.0) {
        vec2 cc = uv - 0.5;
        uv = 0.5 + cc * (1.0 + H.w * 0.16 * dot(cc, cc) * 4.0) * (1.0 - 0.03 * H.w);
        vec2 e = abs(uv - 0.5);
        tvOut = step(0.5, max(e.x, e.y));
    }

    // ---- 모자이크 분해: 네모 칸으로 뭉개지고 칸마다 살짝 흩어짐 (순간이동)
    if (G.z > 1.0) {
        vec2 px = uv * OutSize;
        vec2 cell = floor(px / G.z);
        vec2 jit = (vec2(hash(cell), hash(cell + 7.3)) - 0.5) * G.z * 0.6 * smoothstep(6.0, 40.0, G.z);
        uv = ((cell + 0.5) * G.z + jit) / OutSize;
    }

    // ---- 레인 띠: 화면을 세로 8줄로 잘라 줄마다 위아래로 어긋남 (출발 총성)
    if (B.z > 0.0) {
        float col = floor(texCoord.x * 8.0);
        uv.y += B.z * sin(B.w + col * 2.17) * (0.6 + 0.4 * hash(vec2(col, 3.1)));
    }

    // ---- 좌우 바꾸기: 왼쪽 반과 오른쪽 반이 서로 밀려 자리를 바꿈, 이음매는 보라 빛
    float seam = 0.0;
    if (D.x > 0.0) {
        float s = D.x * 0.5;
        float side = texCoord.x < 0.5 ? 1.0 : -1.0;
        uv.x = fract(uv.x + side * s);
        seam = smoothstep(0.012, 0.0, abs(texCoord.x - 0.5)) * sin(D.x * 3.14159);
    }

    // ---- 물결 (술 취함)
    if (D.z > 0.0) {
        uv.x += D.z * 0.012 * sin(texCoord.y * 18.0 + D.z * 40.0);
        uv.y += D.z * 0.008 * sin(texCoord.x * 14.0 + D.z * 27.0);
    }

    // ---- 사진 판독 슬릿: 슬릿 오른쪽은 슬릿 한 줄이 옆으로 늘어진 것처럼 (슬릿 스캔)
    vec2 suv = uv;
    if (C.z >= 0.0 && C.y > 0.0 && texCoord.x > C.z) {
        float drag = (texCoord.x - C.z);
        suv.x = mix(uv.x, C.z + drag * 0.06, C.y);
    }

    // ---- RGB 갈라짐 + 겹쳐 보임
    float sp = B.y;
    vec3 col;
    col.r = tap(suv + vec2(sp, 0.0)).r;
    col.g = tap(suv).g;
    col.b = tap(suv - vec2(sp, 0.0)).b;

    // ---- 잔상 블러: 가운데(따라가는 주자)는 또렷, 바깥 배경이 한 방향으로 길게 끌림 (로켓·대포)
    if (I.x > 0.0) {
        vec2 cc = (texCoord - 0.5) * vec2(aspect, 1.0);
        float m = smoothstep(0.1, 0.42, length(cc * vec2(1.0, 1.4)));
        vec2 d = normalize(I.yz + 1e-5) * I.x * m / vec2(aspect, 1.0);
        vec3 acc = col;
        for (int k = 1; k <= 12; k++) acc += tap(suv - d * (float(k) / 12.0));
        col = acc / 13.0;
    }

    // ---- 미니어처: 가운데 띠만 또렷, 위아래로 갈수록 흐림 + 장난감처럼 쨍한 색
    if (H.y > 0.0) {
        float b = H.y * smoothstep(0.08, 0.42, abs(texCoord.y - 0.5)) * 0.011;
        if (b > 0.0) {
            vec3 acc = col;
            for (int k = 0; k < 12; k++) {
                float a = float(k) * 2.39996;
                float rr = sqrt((float(k) + 0.5) / 12.0);
                acc += tap(suv + vec2(cos(a), sin(a)) * rr * vec2(b / aspect, b));
            }
            col = acc / 13.0;
        }
        float l = luma(col);
        vec3 pop = clamp(mix(vec3(l), col, 1.0 + 0.7 * H.y), 0.0, 1.0);
        pop = (pop - 0.5) * (1.0 + 0.25 * H.y) + 0.5;
        col = mix(col, pop, H.y);
    }
    if (D.y > 0.0) {
        vec3 g = tap(suv + vec2(D.y, D.y * 0.3));
        col = mix(col, g, 0.42);
    }

    // ---- 사진 판독: 세피아 + 필름 알갱이 + 빨간 슬릿 선 + 위아래 시간 눈금
    if (C.y > 0.0) {
        float l = dot(col, vec3(0.299, 0.587, 0.114));
        vec3 sep = vec3(l * 1.08 + 0.04, l * 0.92 + 0.02, l * 0.72);
        sep += (hash(floor(texCoord * OutSize / 2.0) + C.y * 13.0) - 0.5) * 0.08;
        col = mix(col, sep, C.y);
        if (C.z >= 0.0) {
            float line = smoothstep(0.0025, 0.0, abs(texCoord.x - C.z));
            col = mix(col, vec3(1.0, 0.15, 0.1), line * C.y);
        }
        float tick = step(0.94, fract(texCoord.x * 40.0)) * (step(texCoord.y, 0.035) + step(0.965, texCoord.y));
        col = mix(col, vec3(0.1, 0.08, 0.05), tick * C.y);
    }

    // ---- 위에서 드리우는 거인 그림자 (가장자리 울퉁불퉁)
    if (C.x > 0.0) {
        float wob = 0.05 * sin(texCoord.x * 9.0 + C.x * 6.0) + 0.03 * sin(texCoord.x * 23.0);
        float edgeY = 1.0 - C.x * 1.15 + wob;
        float sh = smoothstep(edgeY - 0.08, edgeY + 0.08, texCoord.y);
        col *= 1.0 - 0.72 * sh;
    }

    // ---- 열화상 (에너지 드링크 / 막판 스퍼트)
    if (H.x > 0.0) {
        float l = luma(col);
        float hot = pow(l, 0.8) + 0.12 * (col.r - col.b);
        col = mix(col, heat(hot), H.x);
        col += (hash(floor(texCoord * OutSize / 3.0) + H.x * 31.0) - 0.5) * 0.05 * H.x;
    }

    // ---- 망점 만화: 색은 4단계로 납작하게, 어두운 곳은 검은 점, 윤곽은 굵은 먹선
    if (G.w > 0.0) {
        vec2 px = texCoord * OutSize;
        vec2 rp = mat2(0.7071, -0.7071, 0.7071, 0.7071) * px / 7.0;
        vec2 f = fract(rp) - 0.5;
        float l = luma(col);
        float dotR = sqrt(max(0.0, 1.0 - l)) * 0.62;
        float ink = 1.0 - smoothstep(dotR - 0.06, dotR + 0.06, length(f));
        vec3 paper = floor(col * 4.0 + 0.5) / 4.0;
        paper = mix(paper, vec3(1.0, 0.97, 0.88), 0.18);
        vec2 o = 1.5 / OutSize;
        float ex = luma(tap(suv + vec2(o.x, 0.0))) - luma(tap(suv - vec2(o.x, 0.0)));
        float ey = luma(tap(suv + vec2(0.0, o.y))) - luma(tap(suv - vec2(0.0, o.y)));
        float edge = smoothstep(0.08, 0.2, length(vec2(ex, ey)));
        vec3 comic = mix(paper, vec3(0.05, 0.04, 0.06), max(ink * 0.85, edge));
        col = mix(col, comic, G.w);
    }

    // ---- 색 반전 (번개)
    col = mix(col, 1.0 - col, B.x);

    // ---- 이음매 빛
    col += vec3(0.75, 0.35, 1.0) * seam;

    // ---- 만화 집중선: 가장자리에서 가운데로 하얀 속도선 (역전)
    if (G.x > 0.0) {
        vec2 cc = (texCoord - 0.5) * vec2(aspect, 1.0);
        float ang = atan(cc.y, cc.x) / 6.28318 + 0.5;
        float n = 150.0;
        float cell = floor(ang * n);
        float fr = fract(ang * n);
        float h = hash(vec2(cell, floor(G.y)));
        float rad = length(cc);
        float start = 0.2 + 0.28 * hash(vec2(cell, floor(G.y) + 5.0));
        float w = 0.12 + 0.38 * smoothstep(start, 0.95, rad);
        float line = step(0.55, h) * smoothstep(start, start + 0.18, rad) * (1.0 - smoothstep(w * 0.6, w, abs(fr - 0.5) * 2.0));
        col = mix(col, vec3(1.0), line * G.x * 0.9);
        col *= 1.0 - 0.25 * G.x * smoothstep(0.45, 0.9, rad);
    }

    // ---- 심장박동: 붉은 테두리가 두근 박자로 조여 옴 + 살짝 흑백
    if (H.z > 0.0) {
        vec2 cc = (texCoord - 0.5) * vec2(aspect, 1.0);
        float rad = length(cc);
        float vig = smoothstep(0.62 - 0.22 * H.z, 0.95, rad);
        float l = luma(col);
        col = mix(col, vec3(l), 0.35 * min(1.0, H.z + 0.3));
        col = mix(col, vec3(0.55, 0.0, 0.03) + col * 0.25, vig * (0.55 + 0.4 * H.z));
    }

    // ---- 물들이기 + 번쩍
    col = mix(col, col * E.rgb * 1.6, E.w);
    col = mix(col, vec3(1.0), A.w);

    // ---- 컷인: 비스듬한 띠 바깥은 어둡게, 띠 위아래 경계에 금빛 선이 왼쪽/오른쪽에서 그어짐
    if (F.x > 0.0 || F.y > 0.0) {
        vec2 c = (texCoord - 0.5) * vec2(aspect, 1.0);
        float yl = c.y - F.z * c.x;
        float half_ = F.w;
        float outside = smoothstep(half_ - 0.01, half_ + 0.01, abs(yl));
        col *= 1.0 - F.x * outside;
        float xn = texCoord.x;
        float d1 = abs(yl - half_), d2 = abs(yl + half_);
        float g1 = exp(-pow(d1 / 0.0035, 2.0)) + 0.4 * exp(-pow(d1 / 0.025, 2.0));
        float g2 = exp(-pow(d2 / 0.0035, 2.0)) + 0.4 * exp(-pow(d2 / 0.025, 2.0));
        g1 *= smoothstep(F.y + 0.02, F.y - 0.02, xn);           // 위 선은 왼쪽에서
        g2 *= smoothstep(1.0 - F.y - 0.02, 1.0 - F.y + 0.02, xn); // 아래 선은 오른쪽에서
        col += vec3(1.0, 0.82, 0.42) * (g1 + g2) * 1.3;
    }

    // ---- 눈꺼풀: 위아래에서 검은 눈꺼풀이 둥글게 닫힘 (낮잠)
    if (D.w > 0.0) {
        vec2 c = (texCoord - 0.5) * vec2(aspect, 1.0);
        float open = 1.0 - D.w;
        float lid = abs(c.y) - open * 0.55 * sqrt(max(0.0, 1.0 - pow(c.x / (aspect * 0.62), 2.0)));
        col *= 1.0 - smoothstep(-0.015, 0.015, lid);
    }

    // ---- TV 중계: 주사선 + 굴러가는 밝은 띠 + 지지직 + 모서리 어둡게, 왼쪽 위 ▶ 와 깜빡이는 빨간 점
    if (H.w > 0.0) {
        float scan = 0.82 + 0.18 * sin(texCoord.y * OutSize.y * 1.5708);
        float roll = smoothstep(0.06, 0.0, abs(fract(texCoord.y - I.w * 0.05) - 0.5)) * 0.12;
        float noise = (hash(floor(texCoord * OutSize / 2.0) + I.w) - 0.5) * 0.09;
        vec3 tv = col * scan + roll + noise;
        tv = mix(vec3(luma(tv)), tv, 0.75) * vec3(0.95, 1.03, 1.0);
        vec2 cc = texCoord - 0.5;
        tv *= 1.0 - smoothstep(0.32, 0.72, length(cc * vec2(1.0, 1.15)));
        vec2 p = (texCoord - vec2(0.1, 0.86)) * vec2(aspect, 1.0);
        float tri = step(0.0, p.x) * step(p.x, 0.035) * step(abs(p.y), 0.02 * (1.0 - p.x / 0.035));
        float dotR = step(length(p - vec2(0.075, 0.0)), 0.012) * step(0.5, fract(I.w * 0.08));
        tv = mix(tv, vec3(1.0), tri);
        tv = mix(tv, vec3(1.0, 0.1, 0.1), dotR);
        col = mix(col, tv, H.w);
        col *= 1.0 - tvOut * H.w;
    }

    fragColor = vec4(col, 1.0);
}

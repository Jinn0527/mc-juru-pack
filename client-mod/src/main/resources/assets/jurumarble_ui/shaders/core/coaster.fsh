#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 새해 이벤트: 마법의 모래 열차 (서버 Coaster → CoasterShow → Cine "coaster").
// 보던 화면이 가운데로 빨려 들어감 → 캄캄한 모래 바람 속, 열차 바로 앞에 금빛 레일이 생기며 달림 → 1월~12월 고리를 지남
// → 마지막 금빛 고리(12월 31일) → 넓은 곳으로 나와 빈 큰 모래시계 앞에서 멈춤. 앞자리에는 같이 탄 사람들의 뒷모습.
// 시각은 CoasterShow 의 글과 맞춤: Boom = (첫 고리, 고리 간격, 도착 시작, 앞자리 사람 수)
uniform sampler2D TexA;     // 스킨 0~4
uniform sampler2D TexB;     // 스킨 5~9
uniform sampler2D TexD;     // 장면 직전 화면

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

int who = 0;
vec4 skinAt(ivec2 p) { p.x += (who % 5) * 64; return who < 5 ? texelFetch(TexA, p, 0) : texelFetch(TexB, p, 0); }
#include <jurumarble_ui:body.glsl>

const float SIZE = 1.8 / 32.0, START = 1.6, GATES = 13.0;
const vec3 GOLD = vec3(1.0, 0.80, 0.42), SAND = vec3(0.86, 0.70, 0.45);

float t;
int N;

// ───────────── 길 ─────────────
float X(float z) { return 7.0 * sin(z * 0.035) + 2.6 * sin(z * 0.09 + 1.3); }
float Y(float z) { return 5.0 * sin(z * 0.05 + 0.5) + 2.2 * sin(z * 0.12) + 3.0 * sin(z * 0.021 + 2.0); }
vec3 P(float z) { return vec3(X(z), Y(z), z); }

float ARRIVE() { return Boom.z; }
// 달린 거리: 출발 → 점점 빨라짐 → 도착하며 천천히 멈춤
float D(float x) {
    float u = max(x - START, 0.0), a = ARRIVE() - START;
    if (u < a) return 9.0 * u + 0.18 * u * u;
    float v = 9.0 + 0.36 * a, k = 0.55, w = u - a;
    return 9.0 * a + 0.18 * a * a + v * (1.0 - exp(-k * w)) / k;
}
float gateT(int i) { return Boom.x + float(i) * Boom.y; }

vec3 hue(int i) {   // 겨울 → 봄 → 여름 → 가을 → 겨울
    float m = float(i);
    return i >= 12 ? GOLD * 1.4 : m < 2.0 ? vec3(0.55, 0.75, 1.0) : m < 5.0 ? vec3(1.0, 0.62, 0.80) : m < 8.0 ? vec3(0.55, 1.0, 0.62) : m < 11.0 ? vec3(1.0, 0.62, 0.30) : vec3(0.85, 0.92, 1.0);
}

// ───────────── 장면 거리 함수 ─────────────
float camZ;
int hitId;          // 0 레일, 1 침목, 2 고리, 3 모래시계, 4 바닥
int gateHit;

float sdTorusZ(vec3 p, float R, float r) { vec2 q = vec2(length(p.xy) - R, p.z); return length(q) - r; }
float sdBox(vec3 p, vec3 b) { vec3 q = abs(p) - b; return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0); }

// 빈 큰 모래시계 자리 (도착하는 곳)
float stopZ() { return -D(Boom.z + 30.0); }
float floorY() { return min(Y(stopZ()), Y(stopZ() - 13.0)) - 1.4; }
vec3 glassAt() { float z = stopZ() - 13.0; return vec3(X(z), floorY() + 4.65, z); }

float map(vec3 p) {
    float best = 1e9;
    hitId = -1;
    vec3 c = P(p.z), q = p - c;
    float front = max(camZ - 24.0 - 6.0 * ease(ARRIVE() - 1.0, ARRIVE() + 3.0, t), -D(Boom.z + 30.0) - 4.0);   // 이 앞은 아직 길이 없음 (멈추는 곳 너머로는 안 깔림)
    if (p.z > front && p.z < camZ + 4.0) {
        float k = sat((p.z - front) / 5.0);       // 생겨나는 중 (0 이면 막 생김)
        float rail = min(length(q.xy - vec2(0.55, 0.0)), length(q.xy + vec2(0.55, 0.0))) - 0.055 * k;
        if (rail * 0.7 < best) { best = rail * 0.7; hitId = 0; }
        float zz = mod(p.z, 1.0) - 0.5;
        float sl = sdBox(vec3(q.x, q.y + 0.1, zz), vec3(0.8 * k, 0.035, 0.11 * k)) * 0.7;
        if (sl < best) { best = sl; hitId = 1; }
    }
    gateHit = -1;
    for (int i = 0; i < 13; i++) {
        float gz = -D(gateT(i));
        if (abs(p.z - gz) > 4.0 || gz > camZ + 3.0 || gz < camZ - 60.0) continue;
        vec3 g = p - P(gz) - vec3(0, 1.0, 0);
        float d = sdTorusZ(g, i >= 12 ? 3.4 : 3.0, i >= 12 ? 0.16 : 0.07);
        if (d < best) { best = d; hitId = 2; gateHit = i; }
    }
    if (t > ARRIVE() - 3.0) {
        vec3 h = p - glassAt();
        // 위아래 원뿔 둘 (속이 빈 유리) + 위아래 판 + 기둥 넷
        float y = abs(h.y), r = mix(0.35, 3.0, sat(y / 4.2));
        float cone = abs(length(h.xz) - r) - 0.05;
        cone = max(cone, y - 4.2);
        float plate = sdBox(vec3(h.x, y - 4.4, h.z), vec3(3.6, 0.22, 3.6));
        vec2 pq = abs(h.xz) - vec2(3.2);
        float pole = max(length(pq) - 0.18, y - 4.4);
        float g = min(cone, min(plate, pole));
        if (g < best) { best = g; hitId = cone < min(plate, pole) ? 3 : 5; }
        float fl = p.y - floorY();
        if (fl < best && length(h.xz) < 40.0) { best = fl; hitId = 4; }
    }
    return best;
}

vec3 normalAt(vec3 p) {
    vec2 e = vec2(0.002, 0);
    return normalize(vec3(map(p + e.xyy) - map(p - e.xyy), map(p + e.yxy) - map(p - e.yxy), map(p + e.yyx) - map(p - e.yyx)));
}

// ───────────── 앞자리 사람들 (카메라 기준) ─────────────
vec3 pos[9]; mat3 mat[9];
void pose() {
    N = min(int(Boom.w + 0.5), 9);
    float drop = sat((P(camZ - 6.0).y - P(camZ).y) * -0.25);     // 내려갈 때 팔을 듦
    for (int i = 0; i < N; i++) {
        int row = i / 2; float side = i % 2 == 0 ? -0.42 : 0.42, h = hash11(float(i) * 7.1 + 3.0);
        pos[i] = vec3(side, -1.02, -1.45 * float(row + 1) - 0.15);
        mat[i] = transpose(turn(vec3(-0.08 + 0.05 * sin(t * 3.0 + h * 9.0) * drop, PI + 0.12 * (h - 0.5), 0.04 * sin(t * 1.7 + h * 20.0))));
    }
}
float person(int id, vec3 ro, vec3 rd, out vec3 alb, out vec3 nor) {
    vec3 o = ro - pos[id]; float b = dot(o, rd), c = dot(o, o) - 1.75;
    if (b * b < c || -b + 1.4 < 0.0) return -1.0;
    who = id; bool slim = skinAt(ivec2(0)).r > 0.5; float arm = slim ? 3.0 : 4.0, best = 1e9, f = float(id), h = hash11(f * 7.1 + 3.0);
    vec3 r0 = mat[id] * o / SIZE, d0 = mat[id] * rd / SIZE;
    float up = sat((P(camZ - 6.0).y - P(camZ).y) * -0.3 + (h > 0.5 ? 0.2 : 0.0)) + ease(ARRIVE() + 1.5, ARRIVE() + 2.5, t), wave = 0.25 * sin(t * 8.0 + f * 2.0);
    for (int i = 0; i < 6; i++) {
        vec3 ctr, e, piv, ang; vec2 uv, uv2;
        if (i == 0) { ctr = vec3(0, 12, 0); e = vec3(4); uv = vec2(0); uv2 = vec2(32, 0); piv = vec3(0, 8, 0); ang = vec3(-0.1 + 0.08 * sin(t * 0.9 + f), 0.25 * sin(t * 0.5 + f * 2.4), 0.0); }
        else if (i == 1) { ctr = vec3(0, 2, 0); e = vec3(4, 6, 2); uv = vec2(16, 16); uv2 = vec2(16, 32); piv = vec3(0); ang = vec3(0); }
        else if (i == 2) { ctr = vec3(-4.0 - arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(40, 16); uv2 = vec2(40, 32); piv = vec3(-5, 6, 0); ang = mix(vec3(-0.6, 0, -0.1), vec3(-2.8 + wave, 0, 0.15), sat(up)); }
        else if (i == 3) { ctr = vec3(4.0 + arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(32, 48); uv2 = vec2(48, 48); piv = vec3(5, 6, 0); ang = mix(vec3(-0.6, 0, 0.1), vec3(-2.8 - wave, 0, -0.15), sat(up)); }
        else if (i == 4) { ctr = vec3(-2, -10, 0); e = vec3(2, 6, 2); uv = vec2(0, 16); uv2 = vec2(0, 32); piv = vec3(-2, -4, 0); ang = vec3(-1.45, 0, -0.05); }
        else { ctr = vec3(2, -10, 0); e = vec3(2, 6, 2); uv = vec2(16, 48); uv2 = vec2(0, 48); piv = vec3(2, -4, 0); ang = vec3(-1.45, 0, 0.05); }
        mat3 m = transpose(turn(ang)); vec3 r = m * (r0 - piv) + piv, q = m * d0, n; vec4 k;
        for (int l = 0; l < 2; l++) {
            float z = box(r, q, ctr, e, l == 0 ? 0.0 : i == 0 ? 0.5 : 0.25, l == 0 ? uv : uv2, e * 2.0, k, n);
            if (z >= 0.0 && z < best && (l == 0 || k.a > 0.5)) { best = z; alb = k.rgb; nor = transpose(mat[id]) * (transpose(m) * n); }
        }
    }
    return best > 1e8 ? -1.0 : best;
}
// 열차 칸 (상자): 카메라 기준
float cart(vec3 ro, vec3 rd, vec3 c, vec3 b, out vec3 nor) {
    vec3 o = ro - c, inv = 1.0 / rd, t0 = (-b * sign(rd) - o) * inv, t1 = (b * sign(rd) - o) * inv; float n = max(max(t0.x, t0.y), t0.z), f = min(min(t1.x, t1.y), t1.z);
    nor = vec3(0); if (n > f || n < 0.0) return -1.0;
    nor = -sign(rd) * step(t0.yzx, t0.xyz) * step(t0.zxy, t0.xyz); return n;
}

// ───────────── 배경: 캄캄한 모래 바람 ─────────────
vec3 back(vec3 d, float px) {
    vec3 c = vec3(0.012, 0.010, 0.018) + nebula(d, vec3(0.30, 0.20, 0.10), vec3(0.18, 0.10, 0.20)) * 0.55;
    vec3 dust = stars(normalize(d + vec3(0, 0, t * 0.02)), px) * SAND;
    c += dust * 0.7;
    float out_ = ease(ARRIVE() - 1.0, ARRIVE() + 2.0, t);     // 넓은 곳: 새벽빛 하늘
    vec3 dawn = mix(vec3(0.05, 0.06, 0.12), vec3(0.55, 0.38, 0.30), pow(sat(1.0 - d.y), 3.0)) + stars(d, px) * 0.6 * sat(d.y * 3.0);
    return mix(c, dawn, out_);
}

vec3 scene(vec2 sc) {
    camZ = -D(t);
    vec3 ro = P(camZ) + vec3(0, 1.0, 0);
    vec3 ahead = P(camZ - 1.2) + vec3(0, 1.0, 0);
    vec3 f = normalize(ahead - ro);
    float roll = (X(camZ - 4.0) - 2.0 * X(camZ) + X(camZ + 4.0)) * 0.35;
    float shake = 0.004 * (noise2(vec2(t * 30.0, 1.0)) - 0.5) * (1.0 - ease(ARRIVE() + 1.0, ARRIVE() + 3.0, t));
    vec3 r = normalize(cross(f, vec3(sin(roll), cos(roll), 0))), u = cross(r, f);
    float zoom = 1.15 - 0.12 * ease(START, START + 1.5, t) + 0.10 * ease(ARRIVE(), ARRIVE() + 3.0, t), px = 1.0 / (zoom * 450.0);
    vec3 rl = normalize(vec3(sc.x * T.z, sc.y + shake * 40.0, -zoom));     // 카메라 기준 방향
    vec3 rd = normalize(r * rl.x + u * rl.y - f * rl.z);

    vec3 col = back(rd, px);
    float tt = 0.0, hitT = 1e9; int id = -1, gi = -1;
    for (int i = 0; i < 90; i++) {
        vec3 p = ro + rd * tt; float d = map(p);
        if (d < 0.003 * tt + 0.002) { hitT = tt; id = hitId; gi = gateHit; break; }
        tt += d; if (tt > 70.0) break;
    }
    if (hitT < 1e8) {
        vec3 p = ro + rd * hitT, n = normalAt(p), l = normalize(vec3(0.3, 0.8, 0.4));
        float fog = exp(-hitT * 0.045), dif = max(dot(n, l), 0.0) * 0.6 + 0.4;
        vec3 c;
        if (id == 0) c = GOLD * (1.1 + 1.2 * pow(max(dot(reflect(rd, n), l), 0.0), 8.0)) * (1.0 + 0.5 * noise2(vec2(p.z * 3.0 - t * 20.0, 1.0)));
        else if (id == 1) c = SAND * 0.35 * dif + GOLD * 0.25 * smoothstep(0.02, 0.0, abs(p.y - P(p.z).y + 0.065));
        else if (id == 2) { float pass = ease(-0.3, 0.0, t - gateT(gi)) * (1.0 - ease(0.0, 0.6, t - gateT(gi))); c = hue(gi) * (0.55 + 1.6 * pass); }
        else if (id == 3) { float fr = pow(1.0 - abs(dot(n, -rd)), 3.0); c = vec3(0.8, 0.9, 1.0) * fr * 1.5 + GOLD * 0.08; }
        else if (id == 5) c = vec3(0.55, 0.42, 0.28) * dif + GOLD * 0.15;
        else c = SAND * 0.32 * (0.85 + 0.3 * noise2(p.xz * 0.7)) * dif;
        col = mix(col, c, id == 2 ? 1.0 : fog);
    }
    // 길 끝에서 레일이 생겨나는 금빛 불꽃
    {
        float fz = max(camZ - 24.0 - 6.0 * ease(ARRIVE() - 1.0, ARRIVE() + 3.0, t), -D(Boom.z + 30.0) - 4.0);
        vec3 tip = P(fz), e = tip - ro; float k = dot(e, rd);
        if (k > 0.0 && k < hitT + 1.0) { float r2 = dot(e, e) - k * k; col += GOLD * 0.10 / (r2 * 0.6 + 0.06) * (0.8 + 0.4 * noise2(vec2(t * 20.0, 3.0))) * (1.0 - ease(ARRIVE(), ARRIVE() + 2.0, t)); }
    }
    // 고리를 지날 때 번쩍
    for (int i = 0; i < 13; i++) { float g = t - gateT(i); if (g > -0.05 && g < 0.5) col += hue(i) * 0.25 * exp(-g * 8.0); }

    // 앞자리 사람들과 열차 칸 (카메라 기준)
    pose();
    vec3 lro = vec3(0), lrd = rl * vec3(1, 1, 1);
    lrd = normalize(vec3(rl.x, rl.y, rl.z));
    float z = 1e9; vec3 alb = vec3(0), nor = vec3(0), a, b; bool any = false;
    for (int i = 0; i < N; i++) { float k = person(i, lro, lrd, a, b); if (k > 0.0 && k < z) { z = k; alb = pow(a, vec3(1.7)) + 0.012; nor = b; any = true; } }
    int rows = (N + 1) / 2;
    for (int i = 0; i <= rows; i++) {
        float k = cart(lro, lrd, vec3(0, -1.35, -1.45 * float(i) - 0.2), vec3(0.75, 0.22, 0.62), b);
        if (k > 0.0 && k < z) { z = k; alb = i == 0 ? vec3(0.55, 0.12, 0.08) : vec3(0.62, 0.14, 0.10); nor = b; any = true; }
    }
    if (any && z < hitT) {
        vec3 wn = normalize(r * nor.x + u * nor.y - f * nor.z);
        float lit = 0.35 + 0.65 * max(dot(wn, normalize(vec3(0.2, 1.0, 0.3))), 0.0);
        vec3 glow = GOLD * 0.35 * (1.0 - ease(ARRIVE(), ARRIVE() + 3.0, t)) + vec3(0.9, 0.7, 0.55) * 0.6 * ease(ARRIVE(), ARRIVE() + 3.0, t);
        col = alb * (vec3(0.06, 0.05, 0.07) + glow * lit);
    }
    return col;
}

void main() {
    t = T.x; vec2 c = texCoord * 2.0 - 1.0;
    vec3 col = vec3(0);
    // 빨려 들어감: 보던 화면이 가운데로 소용돌이치며 작아짐
    float k = ease(0.0, START, t);
    if (k < 1.0) {
        vec2 d = texCoord - 0.5; float a = k * k * 3.0 * (1.0 - length(d));
        vec3 s = vec3(0);
        for (int i = 0; i < 8; i++) {
            float z = 1.0 + k * k * 6.0 * float(i) / 8.0 * 0.15;
            vec2 q = (rot(a) * d) * (1.0 + k * 1.5) / z + 0.5;
            s += texture(TexD, clamp(q, 0.0, 1.0)).rgb;
        }
        s /= 8.0;
        float hole = smoothstep(0.55 * (1.0 - k), 0.0, length(d * vec2(T.z, 1)) - 0.02);
        col = mix(s * (1.0 - k * 0.8), vec3(0), sat(k * 1.3 - 0.3) + hole * k);
    }
    if (t > START - 0.4) {
        vec3 s = grade(scene(c) * 1.5 * (1.0 - 0.22 * dot(c, c) * 0.5));
        col = mix(col, s, ease(START - 0.4, START + 0.3, t));
    }
    fragColor = vec4(col + (hash21(gl_FragCoord.xy + 3.0) - 0.5) / 255.0, 1.0);
}

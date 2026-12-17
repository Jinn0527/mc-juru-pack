#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 별 보기: 보던 화면이 밤이 되고, 물 위에 뜬 보드판 끝에 다 같이 앉아 하늘을 봄.
// 한 사람에 하나씩 별똥별 → 쏟아짐 → 별자리가 이어지고 빛이 한 사람씩 내려옴. 시각은 Boom = (첫 별, 간격, 쏟아지는 때, 앞에서 몇 명이 별을 받는지)
uniform sampler2D TexA;     // 스킨 0~4
uniform sampler2D TexB;     // 스킨 5~9
uniform sampler2D TexD;     // 장면 직전 화면

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

int who = 0;
vec4 skinAt(ivec2 p) { p.x += (who % 5) * 64; return who < 5 ? texelFetch(TexA, p, 0) : texelFetch(TexB, p, 0); }
#include <jurumarble_ui:body.glsl>

const float SIZE = 1.8 / 32.0, GAP = 1.12, CUT = 1.5;
const vec3 LAMP_C = vec3(1.0, 0.56, 0.22), GOLD = vec3(1.0, 0.80, 0.42);

int N, W;
float t, SHOW;          // SHOW = 쏟아지는 때
vec3 lampAt, flash;     // 등불 자리, 별똥별이 세상을 비추는 빛
vec3 pos[10]; mat3 mat[10];

vec3 aim(float az, float el) { az = radians(az); el = radians(el); return vec3(sin(az) * cos(el), sin(el), -cos(az) * cos(el)); }
vec3 tint(int i) {
    int k = i % 6;
    return k == 0 ? vec3(0.45, 0.75, 1.0) : k == 1 ? vec3(1.0, 0.60, 0.30) : k == 2 ? vec3(0.55, 1.0, 0.70) : k == 3 ? vec3(1.0, 0.48, 0.72) : k == 4 ? vec3(0.76, 0.58, 1.0) : vec3(1.0, 0.86, 0.42);
}
float born(int i) { return Boom.x + float(i) * Boom.y; }
float gift(int i) { return SHOW + 6.0 + 0.16 * float(i); }       // 빛이 내려오기 시작하는 때 (1.5초 걸림)

// 한 줄기: a 에서 b 로. k = 얼마나 갔나 (1 이 넘으면 사라지는 중)
vec3 streak(vec3 d, vec3 a, vec3 b, float k, float w, vec3 c, float train) {
    if (k <= 0.0 || k > 4.0) return vec3(0);
    vec3 head = normalize(mix(a, b, min(k, 1.0))), tail = normalize(mix(a, b, clamp(k - 0.6, 0.0, 0.98))), v = head - tail, e = d - tail;
    float s = clamp(dot(e, v) / max(dot(v, v), 1e-6), 0.0, 1.0), r = length(d - normalize(tail + v * s)), live = k < 1.0 ? smoothstep(0.0, 0.12, k) : exp(-(k - 1.0) * 9.0);
    float z = w * (0.12 + 0.88 * s), q = length(d - head);
    vec3 sum = (mix(c, vec3(1), 0.75 * s * s * s) * exp(-r * r / (z * z)) * s * s * 2.6 + c * s * s * (0.30 + 1.5 * train) * w * w / (r * r + w * w * 1.6) + mix(c, vec3(1), 0.6) * (exp(-q * q / (w * w * 2.2)) * 2.4 + 0.10 * w / (q + w))) * live;
    if (train > 0.0) {      // 지나간 자리에 남는 빛
        v = head - a; e = d - a; s = clamp(dot(e, v) / max(dot(v, v), 1e-6), 0.0, 1.0); r = length(d - normalize(a + v * s));
        z = w * (1.0 + 2.2 * max(k - s, 0.0));
        sum += c * train * exp(-r * r / (z * z)) * smoothstep(0.0, 0.35, s) * exp(-max(k - s, 0.0) * 1.35) * (0.55 + 0.45 * noise3(d * 46.0));
    }
    return sum;
}

vec3 meteors(vec3 d) {
    vec3 c = streak(d, aim(-34.0, 47.0), aim(26.0, 27.0), (t - 4.1) / 1.5, 0.0050, vec3(0.80, 0.90, 1.0), 0.18);
    for (int i = 0; i < W; i++) {
        float k = (t - born(i)) / 0.95; if (k < 0.0 || k > 4.0) continue;
        float h = hash11(float(i) * 3.1 + 1.0), g = hash11(float(i) * 5.7 + 2.0), s = i % 2 == 0 ? 1.0 : -1.0;
        c += streak(d, aim(s * (-30.0 + 14.0 * h), 50.0 + 5.0 * g), aim(s * (14.0 + 24.0 * h), 13.0 + 12.0 * g), k, 0.0085, tint(i), 0.5);
    }
    if (t > SHOW && t < SHOW + 7.5) {
        vec3 rad = aim(-6.0, 58.0), sx = normalize(cross(rad, vec3(0, 0, -1))), sy = cross(sx, rad);
        for (int i = 0; i < 24; i++) {     // 모래시계를 건넬 때 쏟아지는 별: 적게, 듬성듬성
            vec3 h = hash33(vec3(float(i) * 1.7, 4.0, 9.0)); float at = SHOW + 5.0 * pow(float(i) / 24.0, 0.85), dur = 0.75 + 0.45 * h.z, k = (t - at) / dur; if (k < 0.0 || k > 3.0) continue;
            float a = 6.2832 * fract(float(i) * 0.618 + 0.13 * h.x), r0 = 0.08 + 0.32 * h.y, r1 = r0 + 0.65 + 0.45 * h.x;
            vec3 o = sx * cos(a) + sy * sin(a);
            c += streak(d, normalize(rad + o * r0), normalize(rad + o * r1), k, 0.0020 + 0.0040 * h.z * h.z * h.z, mix(tint(i), vec3(0.85, 0.92, 1.0), 0.45), 0.10);
        }
    }
    return c;
}

// 별자리: 자리표 q 에서 (가로 ±0.62, 세로 ±1). on = 얼마나 이어졌나
vec2 knot(int i) {
    return i == 0 ? vec2(-0.66, 1) : i == 1 ? vec2(0.66, 1) : i == 2 ? vec2(0.50, 0.56) : i == 3 ? vec2(0.07, 0) : i == 4 ? vec2(0.50, -0.56) : i == 5 ? vec2(0.66, -1) : i == 6 ? vec2(-0.66, -1) : i == 7 ? vec2(-0.50, -0.56) : i == 8 ? vec2(-0.07, 0) : vec2(-0.50, 0.56);
}
vec3 figure(vec2 q, float on, float thin, float big) {
    if (dot(q, q) > 4.5 || on <= 0.0) return vec3(0);
    float line = 0.0, star = 0.0;
    for (int i = 0; i < 10; i++) {
        vec2 a = knot(i), b = knot((i + 1) % 10); float k, go = sat(on * 11.0 - float(i));
        float r = segment(q, a, mix(a, b, go), k); if (go > 0.0) line += exp(-r * r / (thin * thin)) * 0.55 + 0.0012 / (r * r + 0.012) * smoothstep(2.1, 1.0, length(q));
        vec2 e = q - a; float f = sat(on * 14.0 - float(i) * 0.9), g = length(e);
        star += big * f * (exp(-g * g / (thin * thin * 9.0)) * 2.4 + exp(-abs(e.x) * 14.0 - abs(e.y) / thin * 0.9) * 0.8 + exp(-abs(e.y) * 14.0 - abs(e.x) / thin * 0.9) * 0.8);
    }
    return GOLD * line * 0.85 + vec3(1.0, 0.95, 0.85) * star;
}

vec3 C() { return aim(0.0, 37.0); }
vec3 sign_(vec3 d) {        // 하늘의 별자리
    float on = ease(SHOW + 3.4, SHOW + 5.9, t); if (on <= 0.0) return vec3(0);
    vec3 c = C(), x = vec3(1, 0, 0), y = cross(x, c); y *= sign(y.y); float z = dot(d, c); if (z < 0.3) return vec3(0);
    return figure(vec2(dot(d, x), dot(d, y)) / z / 0.235, on, 0.014, 1.0) * (0.9 + 0.1 * sin(t * 2.0));
}

// 오로라: 머리 위 하늘에 떠 있는 커튼. 높이 1~2.6 의 얇은 층을 올려다보며 훑어서 원근이 생김
// (가까운 커튼은 하늘 높이 크게, 먼 쪽은 지평선으로 모임). 아래 끝은 또렷한 초록, 위로 분홍·보라
float curtain(vec2 xz, float k) {       // 커튼 줄에서 얼마나 가까운가 (0~1)
    float o = k * 3.7, z0 = (k == 0.0 ? -1.0 : k == 1.0 ? -2.0 : -3.6) + 0.6 * sin(xz.x * 0.45 + o + t * 0.07) + 0.35 * sin(xz.x * 1.20 - o - t * 0.11) + 0.4 * (noise2(vec2(xz.x * 0.8 + o, t * 0.05)) - 0.5);   // 구불구불 머리 위를 가로지름
    float w = 0.07 + 0.05 * noise2(vec2(xz.x * 0.9 - o, 2.0));
    float dz = xz.y - z0; return exp(-dz * dz / (w * w));
}
vec3 aurora(vec3 d, float a, float fine) {
    if (d.y < 0.03) return vec3(0);
    vec3 sum = vec3(0);
    int steps = fine > 0.5 ? 28 : 12;
    for (int i = 0; i < 28; i++) {
        if (i >= steps) break;
        float h = 1.0 + 2.4 * pow((float(i) + hash21(gl_FragCoord.xy + float(i))) / float(steps), 1.4);   // 아래쪽을 촘촘히
        vec2 xz = d.xz * (h / d.y); float far = length(xz); if (far > 40.0) break;
        float u = h - 1.0;
        for (int k = 0; k < 3; k++) {
            float c = curtain(xz, float(k)); if (c < 0.01) continue;
            float rays = noise2(vec2(xz.x * 26.0 + float(k) * 5.0 + t * 0.5, 1.0 + float(k))) * 0.6 + 0.4 * noise2(vec2(xz.x * 9.0 - t * 0.3, 4.0 + float(k)));
            rays = 0.10 + 0.90 * pow(rays, 3.0) * (0.6 + 0.4 * noise2(vec2(xz.x * 2.2 - t * 0.2, 7.0)));
            float bright = (k == 0 ? 1.0 : k == 1 ? 0.95 : 0.75) * (0.45 + 0.55 * smoothstep(0.2, 0.7, noise2(vec2(xz.x * 0.45 + float(k) * 9.0, t * 0.08))));     // 덩어리져 밝은 곳
            vec3 col = mix(vec3(0.10, 1.0, 0.42), vec3(0.85, 0.25, 0.75), sat(u * 0.9)) * exp(-u * 1.1);
            sum += col * c * rays * bright * smoothstep(40.0, 12.0, far);
        }
    }
    return sum * (2.4 / float(steps)) * 3.2;
}

// 둘레를 한 바퀴 돌면 이어지는 잡음 (뒤쪽에 이음새가 안 생김). f = 1라디안에 몇 개
float anoise(float a, float f, float seed) { return noise2(vec2(cos(a), sin(a)) * f + vec2(seed * 7.3 + 40.0, seed * 3.1 - 20.0)); }

// 뒤쪽 산: 세 겹. 먼 겹일수록 높고 뾰족하며 안개에 묻혀 밝고 푸름. 가까운 겹은 침엽수 숲
float crest(float ang, float f, float seed, int n) {      // 깎인 능선 (봉우리가 뾰족, 골짜기가 둥긂)
    float s = 0.0, a = 0.5, w = 0.0;
    for (int i = 0; i < 5; i++) { if (i >= n) break; float v = 1.0 - abs(2.0 * anoise(ang, f, seed + 3.7 * float(i)) - 1.0); s += a * v * v; w += a; f *= 2.1; a *= 0.48; }
    return s / w;
}
float range(float a, int k) {     // k = 0 먼 산, 1 중간, 2 앞 숲. 높이는 d.y
    if (k == 0) return 0.040 + 0.150 * pow(crest(a, 1.5, 11.0, 5), 1.5) * (0.55 + 0.45 * anoise(a, 0.6, 2.0));
    if (k == 1) return 0.030 + 0.075 * pow(crest(a, 2.6, 2.0, 4), 1.3);
    // 먼 숲: 굵은 굴곡 위에 잔 나뭇잎 결이 겹친 불규칙한 실루엣, 나무 덩어리가 들쭉날쭉
    float h = 0.026 + 0.018 * anoise(a, 4.0, 4.0) + 0.008 * anoise(a, 14.0, 9.0) + 0.0035 * anoise(a, 45.0, 2.0) + 0.0018 * anoise(a, 140.0, 5.0) + 0.0009 * anoise(a, 420.0, 1.0);
    return h + 0.006 * anoise(a, 22.0, 6.0);
}
vec3 mountains(vec3 d, vec3 c, float a) {
    vec3 haze = vec3(0.060, 0.098, 0.190), glow = vec3(0.10, 0.12, 0.22);
    float h0 = range(a, 0), h1 = range(a, 1), h2 = range(a, 2);
    if (d.y < h0) {
        float u = d.y / h0, top = h0 - d.y;
        float rock = fbm3(vec3(cos(a) * 40.0, sin(a) * 40.0, d.y * 120.0), 3);          // 바위 결과 골짜기 그늘
        vec3 m = mix(haze * 0.78, haze * 1.05, u) * (0.82 + 0.30 * rock);
        float snow = smoothstep(0.110, 0.140, h0) * smoothstep(0.040, 0.008, top) * smoothstep(0.42, 0.60, rock + 0.25 * noise3(vec3(cos(a) * 70.0, sin(a) * 70.0, d.y * 300.0)));
        m = mix(m, vec3(0.34, 0.40, 0.55), snow * 0.55);                 // 별빛에 비친 봉우리 눈
        c = mix(m, glow, 0.35 * exp(-d.y * 40.0));                        // 아래쪽은 물안개
    }
    if (d.y < h1) {
        float u = d.y / h1;
        vec3 m = mix(vec3(0.030, 0.052, 0.110), vec3(0.042, 0.070, 0.135), u) * (0.85 + 0.25 * fbm3(vec3(cos(a) * 60.0, sin(a) * 60.0, d.y * 160.0 + 7.0), 3));
        c = mix(m, glow, 0.30 * exp(-d.y * 55.0));
    }
    if (d.y < h2) c = mix(vec3(0.008, 0.013, 0.026), vec3(0.020, 0.032, 0.058), pow(d.y / h2, 3.0)) * (0.85 + 0.3 * noise3(vec3(cos(a) * 260.0, sin(a) * 260.0, d.y * 600.0))) + mix(glow * 0.25, vec3(0), sat(d.y / h2 * 3.0)) + flash * 0.012;
    return c;
}

vec3 sky(vec3 d, float px, float fine) {
    float a = atan(d.x, -d.z), h = max(d.y, 0.0);
    vec3 c = mix(vec3(0.050, 0.085, 0.19), vec3(0.008, 0.013, 0.045), pow(h, 0.42));
    c += vec3(0.10, 0.07, 0.15) * exp(-h * 7.0) * (0.7 + 0.5 * sin(a + 0.8)) + vec3(0.02, 0.10, 0.11) * exp(-h * 13.0);
    vec3 m = normalize(vec3(0.80, 0.42, 0.30)); float b = dot(d, m) + 0.05 * sin(a * 2.0), band = exp(-b * b * 17.0);          // 은하수
    float f = fbm3(d * 3.4 + 2.0, 4), g = fbm3(d * 8.5 + f * 1.6, fine > 0.5 ? 5 : 3), dust = smoothstep(0.36, 0.62, fbm3(d * vec3(6.0, 5.0, 6.0) + 11.0, fine > 0.5 ? 5 : 3)) * exp(-b * b * 60.0);
    c += band * (vec3(0.13, 0.14, 0.26) * pow(f * 1.7, 2.0) + vec3(0.22, 0.12, 0.18) * pow(g * 1.5, 3.0) * exp(-b * b * 40.0)) * (1.0 - 0.80 * dust);
    vec3 s = stars(d, px) * (fine > 0.5 ? 1.25 : 0.35) + starLayer(d.zyx, 210.0, 0.05 + 0.16 * band, px) * 0.42 * (1.0 - 0.7 * dust);
    s *= 0.80 + 0.35 * sin(t * (2.0 + 3.0 * hash31(floor(d * 60.0))) + 40.0 * hash31(floor(d * 60.0) + 3.0));
    c += s * smoothstep(0.02, 0.20, d.y) * (1.0 - 0.35 * ease(SHOW + 3.4, SHOW + 5.0, t));
    c += aurora(d, a, fine) * (1.0 - 0.5 * ease(SHOW, SHOW + 2.0, t));
    c += meteors(d) + sign_(d);
    return mountains(d, c, a);
}

void pose() {
    N = int(S.y + 0.5); W = int(Boom.w + 0.5);
    for (int i = 0; i < N; i++) {
        float s = float((i + 1) / 2) * (i % 2 == 1 ? -1.0 : 1.0) + (N % 2 == 0 ? 0.5 : 0.0), h = hash11(float(i) * 7.1 + 3.0);
        float lean = ease(SHOW + 0.8, SHOW + 2.6, t) * (N > 1 ? 1.0 : 0.0), side = s > 0.0 ? 1.0 : s < 0.0 ? -1.0 : 0.0;     // 별이 쏟아진 뒤 옆 사람 쪽으로 기댐
        pos[i] = vec3(s * GAP - side * 0.10 * lean, 0.34, 0.42 + 0.10 * (h - 0.5) + 0.012 * s * s);
        mat[i] = transpose(turn(vec3(-0.20 - 0.05 * h + 0.012 * sin(t * 1.1 + h * 9.0), PI - 0.045 * s + 0.10 * (h - 0.5), 0.025 * sin(t * 0.7 + h * 20.0) + side * 0.16 * lean * (0.8 + 0.4 * h))));
    }
    flash = vec3(0.55, 0.65, 0.8) * exp(-pow((t - 5.0) / 0.5, 2.0)) * 0.5;
    for (int i = 0; i < W; i++) flash += tint(i) * exp(-pow((t - born(i) - 0.62) / 0.34, 2.0)) * 1.15;
    flash += vec3(0.72, 0.80, 1.0) * 0.35 * ease(SHOW, SHOW + 1.2, t) * (1.0 - ease(SHOW + 4.6, SHOW + 6.0, t));
    flash += GOLD * 0.55 * ease(SHOW + 4.0, SHOW + 6.0, t);
    lampAt = vec3((N % 2 == 0 ? 0.0 : 0.5) * GAP + 0.05, 0.26, 1.75);
}

// 두 팔을 얼마나 드나 (x = 오른팔, y = 왼팔)
vec2 arms(int i) {
    float h = hash11(float(i) * 4.3 + 8.0), own = i < W ? ease(0.0, 0.35, t - born(i)) * (1.0 - ease(1.2, 1.7, t - born(i))) : 0.0;
    float joy = ease(SHOW + 0.3 + h, SHOW + 0.8 + h, t) * (1.0 - ease(SHOW + 4.2, SHOW + 4.9, t)), take = i < W ? ease(gift(i) + 0.4, gift(i) + 1.2, t) : 0.0;
    vec2 a = h < 0.5 ? vec2(own, 0) : vec2(0, own);
    return max(a, max(vec2(h < 0.65, h > 0.35) * joy, vec2(take)));
}
vec3 palm(int i) { return pos[i] + vec3(0, 1.22 + 0.012 * sin(t * 2.0 + float(i)), -0.10); }

float person(int id, vec3 ro, vec3 rd, out vec3 alb, out vec3 nor) {
    vec3 o = ro - pos[id]; float b = dot(o, rd), c = dot(o, o) - 1.75;
    if (b * b < c || -b + 1.4 < 0.0) return -1.0;
    who = id; bool slim = skinAt(ivec2(0)).r > 0.5; float arm = slim ? 3.0 : 4.0, best = 1e9, f = float(id), h = hash11(f * 7.1 + 3.0);
    vec3 r0 = mat[id] * o / SIZE, d0 = mat[id] * rd / SIZE; vec2 up = arms(id);
    float s = pos[id].x, wave = ease(SHOW, SHOW + 1.0, t) * (1.0 - ease(SHOW + 4.2, SHOW + 4.9, t)) * 0.22 * sin(t * 7.0 + f * 2.0);
    float look = 0.0;       // 지나가는 별을 고개로 따라감
    for (int i = 0; i < W; i++) { float k = t - born(i); if (k > 0.0 && k < 1.6) look += (i % 2 == 0 ? 1.0 : -1.0) * mix(-0.45, 0.45, ease(0.0, 0.95, k)) * ease(0.0, 0.2, k) * (1.0 - ease(1.0, 1.6, k)); }
    for (int i = 0; i < 6; i++) {
        vec3 ctr, e, piv, ang; vec2 uv, uv2;
        if (i == 0) { ctr = vec3(0, 12, 0); e = vec3(4); uv = vec2(0); uv2 = vec2(32, 0); piv = vec3(0, 8, 0); ang = vec3(-0.16 - 0.34 * ease(2.8, 6.5, t) - 0.10 * h, -look + 0.16 * sin(t * 0.5 + f * 2.4), 0.06 * sin(t * 0.6 + f)); }
        else if (i == 1) { ctr = vec3(0, 2, 0); e = vec3(4, 6, 2); uv = vec2(16, 16); uv2 = vec2(16, 32); piv = vec3(0); ang = vec3(0); }
        else if (i == 2) { ctr = vec3(-4.0 - arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(40, 16); uv2 = vec2(40, 32); piv = vec3(-5, 6, 0); ang = mix(vec3(0.46, 0, -0.16), vec3(-2.72 + wave, 0, 0.10), up.x); }
        else if (i == 3) { ctr = vec3(4.0 + arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(32, 48); uv2 = vec2(48, 48); piv = vec3(5, 6, 0); ang = mix(vec3(0.46, 0, 0.16), vec3(-2.72 - wave, 0, -0.10), up.y); }
        else if (i == 4) { ctr = vec3(-2, -10, 0); e = vec3(2, 6, 2); uv = vec2(0, 16); uv2 = vec2(0, 32); piv = vec3(-2, -4, 0); ang = vec3(-1.18 + 0.10 * sin(t * 1.6 + f * 3.0), 0, -0.08); }
        else { ctr = vec3(2, -10, 0); e = vec3(2, 6, 2); uv = vec2(16, 48); uv2 = vec2(0, 48); piv = vec3(2, -4, 0); ang = vec3(-1.18 - 0.10 * sin(t * 1.6 + f * 3.0), 0, 0.08); }
        mat3 m = transpose(turn(ang)); vec3 r = m * (r0 - piv) + piv, q = m * d0, n; vec4 k;
        for (int l = 0; l < 2; l++) {
            float z = box(r, q, ctr, e, l == 0 ? 0.0 : i == 0 ? 0.5 : 0.25, l == 0 ? uv : uv2, e * 2.0, k, n);
            if (z >= 0.0 && z < best && (l == 0 || k.a > 0.5)) { best = z; alb = k.rgb; nor = transpose(mat[id]) * (transpose(m) * n); }
        }
    }
    return best > 1e8 ? -1.0 : best;
}

// 물건 상자 하나
float crate(vec3 ro, vec3 rd, vec3 c, vec3 b, out vec3 nor, out vec3 p) {
    vec3 o = ro - c, inv = 1.0 / rd, t0 = (-b * sign(rd) - o) * inv, t1 = (b * sign(rd) - o) * inv; float n = max(max(t0.x, t0.y), t0.z), f = min(min(t1.x, t1.y), t1.z);
    nor = vec3(0); p = vec3(0); if (n > f || n < 0.0) return -1.0;
    nor = -sign(rd) * step(t0.yzx, t0.xyz) * step(t0.zxy, t0.xyz); p = (o + rd * n) / b; return n;
}

vec3 light(vec3 q, vec3 n, vec3 alb, vec3 rd, float dim) {
    vec3 l = lampAt - q; float d2 = dot(l, l), fl = 0.92 + 0.08 * noise2(vec2(t * 5.0, 7.0));
    vec3 c = alb * (vec3(0.040, 0.060, 0.125) * (0.55 + 0.45 * n.y) + vec3(0.06, 0.09, 0.17) * max(-n.z * 0.7 + n.y * 0.5, 0.0));
    c += alb * LAMP_C * fl * dim * 0.80 * max(dot(n, normalize(l)) * 0.8 + 0.2, 0.0) / (0.55 + d2 * 0.75);
    c += alb * flash * (0.04 + 0.15 * max(dot(n, normalize(vec3(0.0, 0.75, -0.55))), 0.0));
    return c + flash * 0.34 * pow(1.0 - max(dot(n, -rd), 0.0), 3.0) * max(n.y * 0.6 - n.z * 0.6, 0.0);
}

const float WATER = -0.42;      // 물높이 (땅은 0)

// 뒤쪽 숲 (앞에서 볼 때만 보임): 깊은 곳에서 청록빛이 새어 나오고, 앞으로 올수록 짙은 남색 실루엣.
// L = 0 가까운 큰 나무(줄기가 휘고 가지가 아치를 이룸), 1 중간 숲, 2 뒤 숲, 3 빛나는 안개 벽
const float FZ[4] = float[4](6.5, 9.0, 12.5, 18.0);
const vec3 TEAL = vec3(0.30, 0.85, 0.90);
float canopy(float x, int L) {      // 나뭇잎 덩어리의 위 끝
    float cs = L == 1 ? 1.5 : 2.1, base = L == 1 ? 3.4 : 4.2, H = 0.0, g = x / cs, id = floor(g);
    for (int j = -1; j <= 1; j++) {
        float i = id + float(j), r = hash11(i * 1.31 + float(L) * 17.0), cx = i + 0.5 + 0.35 * (hash11(i * 2.7 + 5.0) - 0.5), w = 0.65 + 0.45 * r, d = (g - cx) / w;
        if (abs(d) < 1.0) H = max(H, base * (0.8 + 0.4 * r) + cs * 0.55 * w * sqrt(1.0 - d * d));
    }
    return H + 0.10 * cs * (noise2(vec2(x * 6.0 / cs, float(L) * 3.0)) - 0.5);
}
// 큰 나무 한 줄: 아래로 갈수록 넓어지며 뿌리가 갈라지고, 위로는 완만하게 휘며 가늘어짐. 옆 나무로 가지가 아치처럼 넘어감
// rim = 가장자리까지 거리 (빛 테두리용). 0 보다 크면 나무 속
float bigTrees(vec2 p, float gap, float seed, out float rim) {
    float best = -1e9, g = p.x / gap, id = floor(g);
    for (int j = -1; j <= 1; j++) {
        float i = id + float(j), r = hash11(i * 4.1 + seed);
        if (r < 0.2) continue;
        float cx = (i + 0.5 + 0.3 * (hash11(i * 7.3 + seed) - 0.5)) * gap + 0.45 * sin(p.y * 0.35 + r * 9.0);
        float y = max(p.y, 0.0), w = (0.28 + 0.22 * r) * (1.0 - 0.30 * sat(y / 8.0));
        float dx = p.x - cx, flare = exp(-y * 1.8);
        float body = w + 0.9 * w * flare - abs(dx);
        float roots = -1e9;                                                     // 밑동에서 갈라져 땅을 움켜쥔 뿌리 세 갈래
        for (int k = -1; k <= 1; k++) {
            float dir = float(k) * (1.0 + 0.4 * r), rx = dx - dir * (0.55 - y) * 1.6, th = 0.10 * w / 0.3 * sat(1.0 - y / 0.55);
            roots = max(roots, th - abs(rx));
        }
        best = max(best, max(body, roots * step(y, 0.55)));
        float nx = (i + 1.5 + 0.3 * (hash11((i + 1.0) * 7.3 + seed) - 0.5)) * gap, s = (p.x - cx) / (nx - cx);
        if (s > 0.0 && s < 1.0 && hash11(i * 2.3 + seed + 1.0) > 0.45) {
            float ay = 3.0 + 1.5 * r + (1.0 + 0.6 * r) * sin(3.14159 * s), th = (0.14 + 0.08 * r) * (1.0 - 0.5 * sin(3.14159 * s));
            best = max(best, th - abs(p.y - ay));
        }
    }
    rim = best;
    return best;
}
// 늘어진 덩굴: 가지·잎 밑에서 가늘게 드리움
float vines(vec2 p, float from, float seed) {
    float x = p.x * 2.2, id = floor(x), r = hash11(id + seed); if (r < 0.72) return -1.0;
    float len = 0.5 + 1.4 * hash11(id * 3.1 + seed), cx = id + 0.5 + 0.3 * sin(p.y * 1.5 + r * 6.0 + t * 0.4) * (from - p.y) / len * 0.4;
    return (p.y < from && p.y > from - len) ? 0.05 * (1.0 - (from - p.y) / len * 0.7) - abs(x - cx) / 2.2 : -1.0;
}
float forestShape(vec2 p, int L, out float rim) {
    rim = 1.0;
    if (L == 3) return p.y < 9.0 ? 1.0 : -1.0;
    float top, bottom;
    if (L == 0) { top = 6.4 + 0.9 * noise2(vec2(p.x * 0.4, 1.0)) + 0.35 * noise2(vec2(p.x * 1.8, 4.0)); bottom = top - 1.4 - 0.6 * noise2(vec2(p.x * 1.1, 2.0)); }
    else { top = canopy(p.x, L) + 1.0; bottom = top * (0.60 + 0.10 * noise2(vec2(p.x * 1.7, float(L)))) - 0.3 * noise2(vec2(p.x * 4.0, 2.0)); }
    float lumpy = 0.18 * (fbm3(vec3(p * 2.5, float(L) * 4.0), 3) - 0.5);                  // 잎 덩어리 아래 끝이 몽글몽글
    if (p.y < top && p.y > bottom + lumpy) { rim = min(top - p.y, p.y - bottom - lumpy); return 1.0; }
    if (vines(p, bottom + lumpy + 0.05, float(L) * 7.0) > 0.0) { rim = 0.02; return 1.0; }
    float a = bigTrees(p, L == 0 ? 3.4 : L == 1 ? 1.9 : 1.4, 11.0 + float(L) * 5.0, rim);
    return p.y < bottom + 0.4 ? a : -1.0;
}
vec3 forestWall(vec3 p, float rim, int L, vec3 rd) {
    float depth = float(L) / 3.0;
    vec3 dark = mix(vec3(0.010, 0.016, 0.040), vec3(0.05, 0.20, 0.26), depth * depth);            // 앞은 짙은 남색, 뒤로 갈수록 청록
    float bark = fbm3(vec3(p.x * 3.0, p.y * 1.2, float(L)), 3);
    vec3 col = dark * (0.75 + 0.5 * bark);
    float core = exp(-p.x * p.x * 0.02);                                                        // 가운데(사람들 뒤)가 가장 밝게 열림
    col += mix(TEAL, vec3(0.70, 0.75, 1.0), 0.3) * exp(-max(rim, 0.0) * (L == 0 ? 8.0 : 5.0)) * (L == 0 ? 0.28 : 0.14) * (0.5 + core);   // 뒤에서 오는 빛이 가장자리를 비춤
    if (L == 0) { vec3 l = lampAt - p; col += vec3(0.05, 0.04, 0.03) * LAMP_C * 3.0 / (1.0 + dot(l, l) * 0.3); }
    if (L == 3) {                                                                                 // 숲 깊은 곳의 빛나는 안개
        float c = exp(-p.x * p.x * 0.012) * (1.0 - sat(p.y / 7.0));
        col = mix(vec3(0.05, 0.16, 0.26), TEAL * 1.1 + vec3(0.35, 0.25, 0.45) * sat(p.y / 7.0), c) * (0.8 + 0.3 * fbm3(vec3(p.xy * 0.6, 3.0), 3));
        float trunks = smoothstep(0.55, 0.75, noise2(vec2(p.x * 1.3, 0.5))) * (1.0 - sat(p.y / 6.5));
        col = mix(col, col * 0.45, trunks);                                                       // 아주 먼 나무들이 희미하게
    }
    return col;
}
vec3 mist(float depthFrom, float depthTo, float y) {     // 겹 사이의 안개 (아래쪽이 짙음)
    return TEAL * 0.035 * (depthTo - depthFrom) * exp(-max(y, 0.0) * 0.45);
}
vec3 forestScene(vec3 ro, vec3 rd, inout float z, out bool any) {
    any = false; vec3 fog = vec3(0);
    for (int L = 0; L < 4; L++) {
        float k = (FZ[L] - ro.z) / rd.z; if (k <= 0.0 || k > z) return vec3(-1);
        vec3 p = ro + rd * k; if (p.y < -0.05) return vec3(-1);
        float rim; if (forestShape(p.xy, L, rim) > 0.0) {
            any = true; z = k; vec3 c = forestWall(p, rim, L, rd) + fog;
            if (L == 0 && p.y < 0.35) {                                                           // 밑동의 빛나는 버섯
                vec2 m = vec2(p.x * 6.0, p.y * 10.0), mi = floor(m); vec3 h = hash33(vec3(mi, 5.0));
                if (h.x > 0.82 && rim < 0.35 && length((fract(m) - 0.5) * vec2(1.0, 1.6)) < 0.32) c += TEAL * (0.6 + 0.4 * sin(t * 2.0 + h.y * 9.0));
            }
            return c;
        }
        fog += mist(float(L), float(L + 1), p.y);
    }
    return vec3(-1);
}
vec3 shafts(vec3 rd) {      // 숲 위에서 비스듬히 내리는 빛줄기
    float a = atan(rd.x - 0.15, rd.y + 0.35);
    return mix(TEAL, vec3(0.8, 0.85, 1.0), 0.3) * 0.09 * pow(noise2(vec2(a * 11.0, t * 0.05)), 3.0) * exp(-abs(rd.x) * 2.5) * sat(1.0 - rd.y * 1.2) * sat(rd.z * 3.0);
}

// 반딧불이: 풀밭과 물가 위를 느리게 떠다니며 깜빡임
vec3 fireflies(vec3 ro, vec3 rd, float zhit) {
    vec3 s = vec3(0); float on = ease(2.0, 4.0, t);
    for (int i = 0; i < 26; i++) {
        vec3 h = hash33(vec3(float(i) * 3.3, 1.0, 7.0));
        vec3 p = vec3((h.x - 0.5) * 9.0, 0.12 + 0.95 * h.y, -1.0 + 3.6 * h.z);
        p += vec3(sin(t * 0.37 * (0.6 + h.y) + h.x * 20.0) * 0.35, sin(t * 0.53 + h.z * 15.0) * 0.12, cos(t * 0.29 * (0.7 + h.z) + h.y * 11.0) * 0.3);
        float blink = 0.15 + 0.85 * pow(sat(sin(t * (0.8 + 0.9 * h.x) + h.y * 30.0) * 1.3), 4.0);
        vec3 e = p - ro; float k = dot(e, rd); if (k < 0.0 || k > zhit) continue;
        float d2 = dot(e, e) - k * k, w = 0.010;
        s += (h.z > 0.55 ? vec3(0.45, 0.95, 1.0) : vec3(0.75, 1.0, 0.35)) * blink * on * (exp(-d2 / (w * w)) * 1.4 + 0.00012 / (d2 + 0.0012));
    }
    return s;
}

// 물가에 선 풀잎 실루엣 (바람에 끝이 흔들림)
float tuft(float x, float y) {
    float sway = (0.006 + 0.010 * noise2(vec2(t * 0.4, 1.0))) * sin(t * 1.6 + x * 0.9) * y / 0.07;
    x -= sway;
    float h = 0.022 + 0.050 * pow(noise2(vec2(x * 22.0, 2.0)), 1.5), b = 1.0 - abs(fract(x * 110.0 + noise2(vec2(x * 30.0, 4.0)) * 2.0) - 0.5) * 2.0;
    return h * (0.45 + 0.55 * b * b) - y;
}

// 소주병과 잔 (수학으로 깎은 모양). 재료: 1 병 유리, 2 뚜껑, 3 잔
const vec3 BOT1 = vec3(0.38, 0.0, 0.02), BOT2 = vec3(0.62, 0.0, -0.10), CUP1 = vec3(-0.30, 0.0, 0.12), CUP2 = vec3(-0.17, 0.0, -0.06);
float bottle(vec3 p, out float cap) {           // 높이 0~0.40, 바닥 가운데가 원점
    float y = p.y, r = length(p.xz);
    float rad = 0.055 - 0.030 * smoothstep(0.215, 0.325, y) - 0.004 * (1.0 - sat(y / 0.010)) + 0.0015 * smoothstep(0.372, 0.376, y);
    float d = max(max(r - rad, -y), y - 0.405);
    cap = step(0.372, y);
    return d * 0.75;
}
mat3 tipped() { return mat3(0, -1, 0, 1, 0, 0, 0, 0, 1) * mat3(cos(0.5), 0, sin(0.5), 0, 1, 0, -sin(0.5), 0, cos(0.5)); }
float table(vec3 p, out float m, out vec3 lp) {
    float cap, d = 1e9, e; vec3 q;
    q = p - (lampAt * vec3(1, 0, 1) + BOT1); e = bottle(q, cap); if (e < d) { d = e; m = 1.0 + cap; lp = q; }
    q = tipped() * (p - (lampAt * vec3(1, 0, 1) + BOT2 + vec3(0, 0.054, 0))) + vec3(0, 0.20, 0); e = bottle(q, cap); if (e < d) { d = e; m = 1.0 + cap; lp = q + vec3(0, 0, 10); }
    for (int i = 0; i < 2; i++) {
        q = p - (lampAt * vec3(1, 0, 1) + (i == 0 ? CUP1 : CUP2)); float r = length(q.xz);
        e = max(max(r - (0.031 + 0.006 * q.y / 0.075), -q.y), q.y - 0.075); if (e < d) { d = e; m = 3.0; lp = q; }
    }
    return d;
}
vec3 tableNormal(vec3 p) {
    float m; vec3 lp; vec2 k = vec2(0.0008, 0);
    return normalize(vec3(table(p + k.xyy, m, lp) - table(p - k.xyy, m, lp), table(p + k.yxy, m, lp) - table(p - k.yxy, m, lp), table(p + k.yyx, m, lp) - table(p - k.yyx, m, lp)));
}
vec3 glassLook(vec3 p, vec3 n, vec3 rd, float m, vec3 lp) {
    vec3 L = lampAt - p; float dl = length(L); L /= dl;
    float fres = 0.04 + 0.96 * pow(1.0 - max(dot(n, -rd), 0.0), 5.0);
    vec3 rf = reflect(rd, n), env = sky(normalize(vec3(rf.x, abs(rf.y) + 0.05, rf.z)), 0.003, 0.0) * 0.7 + LAMP_C * pow(max(dot(rf, L), 0.0), 90.0) * 6.0 + LAMP_C * pow(max(dot(rf, L), 0.0), 12.0) * 0.4;
    float near = 1.0 / (0.4 + dl * dl * 2.5), back = pow(max(dot(rd, L), 0.0), 3.0), wrap = max(dot(n, L) * 0.6 + 0.4, 0.0);
    if (m > 2.5) {          // 소주잔: 투명, 아래쪽엔 맑은 술
        vec3 tr = vec3(0.30, 0.27, 0.12) * LAMP_C * near * 0.9 + LAMP_C * (0.25 * wrap + 0.9 * back) * near;     // 뒤의 풀밭이 비쳐 보임
        if (lp.y < 0.045) tr += vec3(0.10, 0.12, 0.14) * near + LAMP_C * 0.15 * near;
        return mix(tr, env, fres * 0.9 + 0.08) + LAMP_C * smoothstep(0.072, 0.075, lp.y) * 0.25 * near;
    }
    if (m > 1.5) {          // 초록 쇠뚜껑, 홈이 파임
        float rib = 0.6 + 0.4 * sin(atan(lp.z, lp.x) * 36.0);
        vec3 al = vec3(0.10, 0.32, 0.16) * rib;
        return al * (0.06 + LAMP_C * wrap * near * 1.2) + env * 0.35 * rib;
    }
    bool lying = lp.z > 5.0; if (lying) lp.z -= 10.0;
    vec3 green = vec3(0.05, 0.45, 0.20);
    float full = lying ? 0.0 : step(lp.y, 0.255);                    // 서 있는 병은 술이 어깨까지
    vec3 tr = green * (0.025 + (0.55 * wrap + 1.6 * back) * near * LAMP_C) * (0.55 + 0.45 * full) + green * green * back * near * full * 1.2;
    float ang = atan(lp.z, lp.x), lab = step(0.075, lp.y) * step(lp.y, 0.175) * step(abs(ang - 0.6), 2.4);   // 종이 상표 (뒤쪽은 비침)
    if (lab > 0.5) {
        vec3 paper = vec3(0.86, 0.88, 0.84);
        paper = mix(paper, vec3(0.12, 0.30, 0.62), step(0.150, lp.y) * step(lp.y, 0.163));             // 파란 띠
        paper = mix(paper, vec3(0.12, 0.30, 0.62), step(abs(lp.y - 0.118), 0.016) * step(abs(ang - 0.6), 0.34) * 0.85);   // 가운데 무늬
        paper = mix(paper, vec3(0.75, 0.15, 0.12), step(length(vec2((ang - 0.6) * 0.056, lp.y - 0.092)), 0.006));      // 빨간 점
        return paper * (0.05 + LAMP_C * wrap * near * 1.1) + env * fres * 0.3;
    }
    return mix(tr, env, fres) + env * 0.05 + green * 0.02;
}

vec3 scene(vec2 c) {
    pose();
    float far = max(3.9, 1.5 + 0.60 * float(N)), k0 = ease(CUT, 7.0, t), up = ease(3.0, 7.0, t), fin = ease(SHOW + 2.6, SHOW + 6.2, t);
    vec3 ro = vec3(mix(1.3, 0.0, k0) + 0.10 * sin(t * 0.17), mix(1.75, 1.02, k0) + 0.02 * sin(t * 0.6), mix(far + 0.2, far + 0.7, k0) - 0.35 * fin);
    vec3 f = normalize(mix(vec3(-ro.x * 0.16, -0.06, -1), aim(0.0, 19.0 + 2.5 * fin), up));
    float rise = ease(T.y - 4.2, T.y - 0.2, t);                     // 끝: 하늘로 천천히 올라감
    ro += vec3(0, 2.2, 0.6) * rise * rise; f = normalize(mix(f, aim(0.0, 62.0), rise));
    if (t > 2.7 && t < 5.6) {                                       // 앞에서 다 같이 하늘 보는 얼굴 한 컷
        float k = (t - 2.7) / 2.9;
        ro = vec3(0.30 * sin(t * 0.3), 1.75 + 0.08 * k, -3.2 - 0.30 * k);
        f = normalize(vec3(0.0, 1.35, 0.40) - ro);
    }
    vec3 r = normalize(cross(f, vec3(0.010 * sin(t * 0.3), 1, 0))), u = cross(r, f);
    float zoom = 1.30, px = 1.0 / (zoom * 450.0); vec3 rd = normalize(f * zoom + r * c.x * T.z + u * c.y);

    float z = 1e9; vec3 alb = vec3(0), n = vec3(0), col = vec3(0), a, b, q; bool hit = false; float dim = 1.0;
    if (rd.y < 0.0) {
        float k = -ro.y / rd.y; q = ro + rd * k;
        if (q.z > 0.0 && abs(q.x) < 60.0) {         // 호숫가 땅
            z = k; hit = true; n = vec3(0, 1, 0);
            // 호숫가 풀밭: 풀잎 결, 이끼 낀 곳과 흙이 드러난 곳, 들꽃, 물가 쪽은 젖은 돌
            float patch_ = fbm3(vec3(q.xz * 0.9, 1.0), 3), blade = noise2(q.xz * vec2(55.0, 9.0) + noise2(q.xz * 4.0) * 3.0 + vec2(0.35 * sin(t * 1.4 + q.x * 0.8 + q.z * 1.3), 0.0)), fine2 = noise2(q.xz * 140.0);
            alb = mix(vec3(0.20, 0.30, 0.11), vec3(0.30, 0.38, 0.14), patch_) * (0.80 + 0.30 * blade) * (0.90 + 0.2 * fine2);
            alb = mix(alb, vec3(0.20, 0.15, 0.10), smoothstep(0.66, 0.76, fbm3(vec3(q.xz * 1.6, 5.0), 3)) * 0.45);       // 흙
            vec2 fc = q.xz * 7.0, fi = floor(fc); vec3 fh = hash33(vec3(fi, 3.0));
            if (fh.x > 0.86 && length(fract(fc) - 0.3 - 0.4 * fh.yz) < 0.09 + 0.04 * fh.y)                                   // 들꽃
                alb = fh.y < 0.4 ? vec3(0.85, 0.85, 0.80) : fh.y < 0.7 ? vec3(0.85, 0.70, 0.25) : vec3(0.55, 0.40, 0.85);
            alb *= 0.90 + 0.14 * sin(q.x * 1.1 - t * 1.2 + q.z * 2.3);      // 바람결이 풀밭을 쓸고 지나감
            n = normalize(vec3((blade - 0.5) * 0.35, 1.0, (fine2 - 0.5) * 0.25));
            float lip = 0.10 + 0.08 * noise2(vec2(q.x * 3.0, 1.0));
            if (q.z < lip) { float st = noise2(q.xz * vec2(9.0, 30.0)); alb = mix(vec3(0.20, 0.20, 0.22), vec3(0.32, 0.31, 0.30), st) * (0.7 + 0.4 * fine2); n = normalize(vec3((st - 0.5) * 0.8, 1.0, 0.3)); }   // 물가의 젖은 돌
            for (int i = 0; i < N; i++) { vec2 w = (q.xz - pos[i].xz) * vec2(1.0, 1.15); dim *= 1.0 - 0.62 * exp(-dot(w, w) * 7.0); }
        } else {                                     // 물: 하늘이 거울처럼 비침
            float w = (WATER - ro.y) / rd.y; q = ro + rd * w; float fade = 1.0 / (1.0 + w * 0.05);
            vec2 wv = vec2(noise2(q.xz * vec2(1.1, 2.6) + t * 0.35) - 0.5, noise2(q.xz * vec2(1.4, 3.1) - t * 0.28 + 9.0) - 0.5) * 0.055 * fade + (vec2(noise2(q.xz * 0.35 + t * 0.12), noise2(q.xz * 0.35 + 4.0 - t * 0.1)) - 0.5) * 0.03;
            vec3 m = normalize(vec3(rd.x + wv.x, abs(rd.y) + 0.004 + abs(wv.y) * 0.4, rd.z));
            float steep = sat(-rd.y * 2.2 - 0.25);                         // 가까이 내려다보는 물은 어둡고 흐릿하게
            col = sky(m, px * (4.5 + 30.0 * steep), 0.0) * mix(0.82, 0.30, sat(-rd.y * 2.0)) + vec3(0.002, 0.006, 0.014);
            col = mix(col, vec3(0.010, 0.018, 0.035) + col * 0.08, steep * 0.85);
            if (m.z > 1e-4) {                                                // 땅 끝 언덕 면과 뒤 숲이 물에 비침
                float k2 = -q.z / m.z, py = q.y + m.y * k2;
                if (k2 > 0.0 && py < 0.0) col = vec3(0.010, 0.012, 0.020) + col * 0.15;
                else if (k2 > 0.0) { float zz = 1e9; bool any; vec3 fc = forestScene(q, m, zz, any); if (any) col = fc * 0.45 + col * 0.1; }
            }
            col += vec3(0.045, 0.075, 0.13) * exp(-abs(rd.y) * 42.0);
        }
    } else col = sky(rd, px, 1.0) + vec3(0.045, 0.075, 0.13) * exp(-abs(rd.y) * 42.0);

    if (rd.z > 1e-4) {                                              // 앞에서 볼 때: 땅 끝의 흙·돌 언덕 면, 뒤쪽 숲
        float k = (0.0 - ro.z) / rd.z; vec3 pq = ro + rd * k;
        if (k > 0.0 && k < z && pq.y < 0.0 && pq.y > WATER && abs(pq.x) < 60.0) {
            z = k; hit = false; q = pq;
            float st = fbm3(vec3(pq.x * 3.0, pq.y * 5.0, 2.0), 4), wet = smoothstep(WATER + 0.16, WATER, pq.y);
            vec3 dirt = mix(vec3(0.060, 0.045, 0.035), vec3(0.100, 0.085, 0.070), st);
            vec3 rock = mix(vec3(0.07, 0.07, 0.08), vec3(0.15, 0.15, 0.16), noise2(pq.xy * vec2(6.0, 9.0)));
            vec3 bal = mix(dirt, rock, smoothstep(0.45, 0.6, st + 0.25 * wet)) * (1.0 - 0.45 * wet);
            bal = mix(bal, vec3(0.10, 0.16, 0.06), smoothstep(-0.10, -0.02, pq.y) * (0.5 + 0.5 * noise2(pq.xy * vec2(20.0, 4.0))));   // 위쪽은 풀과 이끼가 늘어짐
            col = bal * (vec3(0.10, 0.13, 0.22) + flash * 0.25) + vec3(0.03, 0.05, 0.08) * wet * noise2(pq.xy * 30.0);
        }
        bool any; vec3 fc = forestScene(ro, rd, z, any);
        if (any) { hit = false; col = fc + shafts(rd); }
        else if (rd.y > 0.0) col += shafts(rd) * 0.6;
        if (ro.z < -1.2) {                                              // 앞쪽 테두리: 화면 위를 가리는 어두운 가지와 잎 (흐릿하게)
            k = (-1.2 - ro.z) / rd.z; pq = ro + rd * k;
            float edge = 2.55 + 0.30 * abs(pq.x) * abs(pq.x) * 0.25 - 0.25 * fbm3(vec3(pq.x * 1.8, 1.0, 3.0), 4) - 0.12 * noise2(vec2(pq.x * 7.0, 2.0));
            float hang = vines(pq.xy, edge + 0.05, 31.0);
            float a2 = smoothstep(-0.03, 0.03, pq.y - edge) + (hang > 0.0 ? 1.0 : 0.0);
            if (a2 > 0.0 && k < z) col = mix(col, vec3(0.004, 0.008, 0.018) + TEAL * 0.03 * exp(-max(pq.y - edge, 0.0) * 12.0), sat(a2));
        }
    }
    bool shade = hit; float glow = 0.0; int hid = -1;
    if (abs(rd.z) > 1e-4) {                                         // 물가 풀잎
        float k = (0.13 - ro.z) / rd.z; vec3 pq = ro + rd * k;
        if (k > 0.0 && k < z && pq.y > 0.0 && abs(pq.x) < 16.0 && tuft(pq.x, pq.y) > 0.0) { z = k; shade = true; dim = 1.0; n = normalize(vec3(0, 0.35, sign(-rd.z))); alb = mix(vec3(0.10, 0.16, 0.06), vec3(0.20, 0.27, 0.10), pq.y / 0.07); }
    }
    for (int i = 0; i < N; i++) { float k = person(i, ro, rd, a, b); if (k > 0.0 && k < z) { z = k; alb = pow(a, vec3(1.7)) + 0.012; n = b; shade = true; dim = 1.0; hid = i; } }
    { // 등불과 술병
        float k = crate(ro, rd, lampAt + vec3(0, -0.02, 0), vec3(0.13, 0.17, 0.13), b, q);
        if (k > 0.0 && k < z) { z = k; n = b; shade = true; float bar = max(step(0.80, abs(q.y)), max(step(0.80, abs(q.x)) * step(0.80, abs(q.z)), 0.0)); alb = vec3(0.10, 0.07, 0.05); if (bar < 0.5) { shade = false; col = LAMP_C * vec3(1.5, 1.35, 1.1) * (1.15 - 0.45 * abs(q.y)) * (0.92 + 0.08 * noise2(vec2(t * 5.0, 7.0))); } }
    }
    if (shade) { q = ro + rd * z; col = light(q, n, alb, rd, dim); }
    if (hid >= 0 && hid < W) {                                      // 내 소원 별이 지나갈 때 그 별 색으로 빛남
        float g = exp(-pow((t - born(hid) - 0.9) / 0.7, 2.0)) + 0.25 * ease(gift(hid) + 0.4, gift(hid) + 1.4, t);
        col += tint(hid) * g * (0.10 + 0.35 * pow(1.0 - max(dot(n, -rd), 0.0), 2.0));
    }
    if (hit && hid < 0) for (int i = 0; i < W; i++) {               // 그 빛이 풀밭에도 번짐
        vec2 w = q.xz - pos[i].xz; col += tint(i) * exp(-pow((t - born(i) - 0.9) / 0.7, 2.0)) * 0.10 * exp(-dot(w, w) * 4.0);
    }
    {   // 소주병과 잔
        vec3 cc = lampAt * vec3(1, 0, 1) + vec3(0.15, 0.2, 0.0), oc = ro - cc; float bb = dot(oc, rd), c2 = dot(oc, oc) - 0.55 * 0.55, hd = bb * bb - c2;
        if (hd > 0.0) {
            float k = max(-bb - sqrt(hd), 0.0), kend = min(-bb + sqrt(hd), z), m; vec3 lp;
            for (int i = 0; i < 80; i++) {
                if (k > kend) break;
                float d = table(ro + rd * k, m, lp);
                if (d < 0.0004) { vec3 p = ro + rd * k; vec3 nn = tableNormal(p); table(p, m, lp); col = glassLook(p, nn, rd, m, lp); z = k; break; }
                k += max(d, 0.0006);
            }
        }
    }
    { vec3 l = lampAt - ro; float k = dot(l, rd); if (k < z + 0.3) { float r2 = dot(l, l) - k * k; col += LAMP_C * 0.016 / (r2 + 0.055); } }
    col += fireflies(ro, rd, z);

    // 별자리에서 한 사람씩 내려오는 빛, 머리 위에 받아 든 것
    for (int i = 0; i < W; i++) {
        float g = t - gift(i); if (g < 0.0) continue;
        vec3 to = palm(i), from = ro + C() * 30.0; float k = ease(0.0, 1.5, g), s; k *= k * 0.4 + 0.6;
        vec3 p1 = mix(from, to, k), p0 = mix(from, to, max(0.0, k - 0.30 * (1.0 - ease(1.3, 2.1, g))));
        vec3 e1 = p1 - ro, e0 = p0 - ro; vec2 h1 = vec2(dot(e1, r), dot(e1, u)) / dot(e1, f) * zoom, h0 = vec2(dot(e0, r), dot(e0, u)) / dot(e0, f) * zoom, me = c * vec2(T.z, 1);
        float d = segment(me, h0, h1, s), w = 0.006; float live = 1.0 - ease(1.5, 2.2, g);
        col += GOLD * live * (exp(-d * d / (w * w)) * s * s * 1.6 + s * s * 0.0035 / (d + 0.008));
        vec2 m = me - h1; float gl = length(m), on = ease(1.2, 1.8, g);
        col += GOLD * (exp(-gl * gl / 0.00035) * 1.6 * (1.0 - on) + 0.0030 / (gl + 0.05));
        col += figure(m / (0.25 * zoom / dot(e1, f)), on, 0.065, 0.12) * 1.5 * on;
        col += GOLD * 0.25 * exp(-pow((g - 1.4) / 0.16, 2.0)) * 0.03 / (gl * gl + 0.03);
    }
    return col;
}

void main() {
    t = T.x; SHOW = Boom.z; vec2 c = texCoord * 2.0 - 1.0; vec3 col;
    float into = ease(0.55, 0.0, CUT + 0.75 - t);       // 보던 화면 → 밤
    vec3 old = vec3(0);
    if (into < 1.0) {   // 위에서부터 어두워지고 그 자리에 별이 돋음
        float down = sat(t * 1.15 - (1.0 - texCoord.y) * 0.75);
        old = pow(texture(TexD, texCoord).rgb, vec3(1.8)); float g = dot(old, vec3(0.3, 0.55, 0.15));
        old = mix(old, mix(vec3(g), old, 0.25) * vec3(0.16, 0.26, 0.55) * 0.55, down) * (1.0 - 0.75 * sat(t - 0.8));
        N = W = 0; flash = vec3(0);
        old += stars(normalize(vec3(c.x * T.z, c.y + 1.1, -1.4)), 0.0015) * down * smoothstep(0.25, 0.9, texCoord.y) * sat(t * 1.4 - 0.4);
    }
    col = into > 0.0 ? scene(c) : vec3(0);
    col = grade(col * 1.5 * (1.0 - 0.26 * dot(c, c) * 0.5));
    col = mix(pow(old, vec3(1.0 / 1.8)), col, into);
    fragColor = vec4(col + (hash21(gl_FragCoord.xy + 3.0) - 0.5) / 255.0, 1.0);
}

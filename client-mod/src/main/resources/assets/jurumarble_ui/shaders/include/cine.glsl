// 마피아 우주 장면 공통: 잡음, 별, 블랙홀, 색 다듬기
layout(std140) uniform Cine {
    mat4 Inv;       // 찍은 화면 → 카메라 기준 자리
    mat4 Fwd;       // 그 반대
    vec4 T;         // 시간(초), 길이, 가로세로 비율, 무늬 번호
    vec4 S;         // 사람·우주선이 있는지, 얇은 팔, 화면 자르기 배율, 떨림 세기
    vec4 Cam;       // 찍은 카메라의 우주선 기준 자리, 찍은 화면의 가로세로 비율
    vec4 Boom;      // 원자로의 우주선 기준 자리
};

const float PI = 3.14159265;

float hash11(float p) { p = fract(p * 0.1031); p *= p + 33.33; return fract(p * (p + p)); }
float hash21(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
float hash31(vec3 p) { p = fract(p * 0.1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
vec3 hash33(vec3 p) { p = fract(p * vec3(0.1031, 0.1030, 0.0973)); p += dot(p, p.yxz + 33.33); return fract((p.xxy + p.yxx) * p.zyx); }

float noise2(vec2 p) {
    vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash21(i), hash21(i + vec2(1, 0)), f.x), mix(hash21(i + vec2(0, 1)), hash21(i + vec2(1, 1)), f.x), f.y);
}
float noise3(vec3 p) {
    vec3 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash31(i), hash31(i + vec3(1, 0, 0)), f.x), mix(hash31(i + vec3(0, 1, 0)), hash31(i + vec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash31(i + vec3(0, 0, 1)), hash31(i + vec3(1, 0, 1)), f.x), mix(hash31(i + vec3(0, 1, 1)), hash31(i + vec3(1, 1, 1)), f.x), f.y), f.z);
}
float fbm3(vec3 p, int n) { float a = 0.5, s = 0.0; for (int i = 0; i < n; i++) { s += a * noise3(p); p = p * 2.03 + 17.1; a *= 0.5; } return s; }

mat2 rot(float a) { float c = cos(a), s = sin(a); return mat2(c, s, -s, c); }
float sat(float x) { return clamp(x, 0.0, 1.0); }
float ease(float a, float b, float x) { x = sat((x - a) / (b - a)); return x * x * (3.0 - 2.0 * x); }

// 별 한 겹. 칸마다 하나, 크기는 px(화면 한 점의 각도)보다 작아지지 않게 해서 반짝거림을 막음
vec3 starLayer(vec3 d, float n, float rare, float px) {
    vec3 q = d * n, c = floor(q), s = vec3(0);
    vec3 h = hash33(c);
    if (h.x > rare) return s;
    vec3 at = normalize(c + 0.25 + 0.5 * hash33(c + 7.7));
    float w = max(px * 0.9, 0.0005 + 0.0007 * h.y * h.y), r = length(d - at) / w;
    float power = pow(h.z, 5.0) * 2.6 + 0.25;
    vec3 tint = mix(vec3(0.62, 0.76, 1.0), vec3(1.0, 0.78, 0.55), step(0.72, h.y));
    return mix(vec3(1), tint, 0.7) * power * exp(-r * r * 1.4);
}
vec3 stars(vec3 d, float px) { return starLayer(d, 40.0, 0.07, px) + 0.45 * starLayer(d.yzx, 92.0, 0.05, px) + 0.22 * starLayer(d.zxy, 150.0, 0.07, px); }

// 먼 성운: 어두운 바탕에 옅게
vec3 nebula(vec3 d, vec3 a, vec3 b) {
    float w = fbm3(d * 2.1 + 3.0, 3), f = fbm3(d * 3.2 + w * 2.2, 5), g = fbm3(d * 5.0 - w * 1.7 + 9.0, 4);
    return a * pow(sat(f * 1.9 - 0.62), 2.2) + b * pow(sat(g * 1.9 - 0.75), 2.4);
}

// 블랙홀 둘레의 불타는 고리: 반지름 r(1 = 사건의 지평선), 각도 a. rgb = 빛, a = 가리는 정도
vec4 disk(vec3 p, vec3 rd, float time, float flare) {
    float r = length(p.xz);
    if (r < 2.4 || r > 11.5) return vec4(0);
    float a = atan(p.z, p.x), w = 2.6 * pow(r, -1.5);
    // 안쪽이 더 빨리 도는 것을 두 무늬를 번갈아 섞어서 (안 그러면 실처럼 감겨 버림)
    float n = 0.0;
    for (int i = 0; i < 2; i++) {
        float k = fract(time / 9.0 + 0.5 * float(i)), u = a + (k - 0.5) * 9.0 * w;
        vec2 c = vec2(cos(u), sin(u)) * r;
        float s = fbm3(vec3(c * 0.55, r * 2.4 + 31.0 * float(i)), 4) * 0.62 + 0.38 * noise3(vec3(c * 0.18, r * 8.5));
        n += s * (1.0 - abs(2.0 * k - 1.0));
    }
    float edge = smoothstep(2.4, 3.1, r) * smoothstep(11.5, 6.0, r);
    float body = edge * smoothstep(0.22, 0.75, n + 0.22 * smoothstep(7.0, 3.0, r));
    vec3 v = normalize(vec3(-p.z, 0.0, p.x)) * 0.72 * pow(3.0 / r, 0.5);      // 다가오는 쪽이 밝고 푸름
    float dop = 1.0 / (1.0 + dot(v, rd)), heat = pow(3.0 / r, 0.95) * mix(1.0, dop, 0.55);
    vec3 col = mix(vec3(0.75, 0.10, 0.02), vec3(1.0, 0.46, 0.13), sat(heat * 1.7 - 0.25));
    col = mix(col, vec3(1.0, 0.88, 0.68), sat(heat * 1.5 - 0.75));
    col = mix(col, vec3(0.80, 0.90, 1.0), sat(heat - 1.15));
    return vec4(col * body * pow(heat, 1.35) * dop * dop * 1.05 * flare, body * 0.86);
}

vec3 grade(vec3 c) { c = max(c, 0.0); c = (c * (2.51 * c + 0.03)) / (c * (2.43 * c + 0.59) + 0.14); return pow(clamp(c, 0.0, 1.0), vec3(1.0 / 1.12)); }

// ── 우주선 조각 ── (찍은 우주선 화면을 쪼갤 때. bake 와 boom 이 같은 값을 씀)
const int PIECES = 20;
vec3 piece(int i) {     // 원자로(뒤쪽)에 가까울수록 잘게
    float f = float(i), h = (f + 0.5 + 0.7 * (hash11(f * 3.7 + 1.0) - 0.5)) / float(PIECES);
    return vec3(mix(2.0, 178.0, pow(h, 1.45)), 8.0 + 10.0 * (hash11(f * 7.3 + 2.0) - 0.5), mix(8.0, 98.0, fract(f * 0.618034 + 0.21)));
}
vec3 placeAt(vec2 uv, float depth) { vec4 p = Inv * vec4(uv * 2.0 - 1.0, max(depth, 1e-6), 1.0); return p.xyz / p.w; }
float unpackFar(vec3 c) { return dot(c, vec3(65280.0, 255.0, 255.0 / 256.0)) / 65536.0 * 512.0; }
vec3 packFar(float d) { float v = clamp(d / 512.0, 0.0, 0.999999) * 256.0; float a = floor(v); v = (v - a) * 256.0; float b = floor(v); return vec3(a, b, floor((v - b) * 256.0)) / 255.0; }

// 멀리 있는 블랙홀 (추방 장면과 같은 것). ro = 블랙홀 기준 눈 자리. 돌려주는 값: 빛, 뒤가 비치는 정도. dir = 휘어서 나간 방향
vec4 hole(vec3 ro, vec3 rd, float time, out vec3 dir) {
    float b = -dot(ro, rd); vec3 p = ro + rd * max(0.0, b - 13.0), v = rd, sum = vec3(0), c3 = cross(p, v);
    float h2 = dot(c3, c3), trans = 1.0; dir = rd;
    if (h2 > 169.0 || b < 0.0) return vec4(0, 0, 0, 1);
    for (int i = 0; i < 80; i++) {
        float r = length(p);
        if (r < 1.0) return vec4(sum, 0);
        if (r > 13.5 && dot(p, v) > 0.0) break;
        float st = max(0.04, (r - 0.9) * 0.18);
        if (abs(p.y) < 1.2) st = min(st, 0.12 + 0.6 * abs(p.y) + 0.02 * r);
        vec3 q = p + v * st;
        v = normalize(v - 1.5 * h2 * p / (r * r * r * r * r) * st);
        if (p.y * q.y < 0.0) { vec4 k = disk(mix(p, q, p.y / (p.y - q.y)), v, time, 1.0); sum += trans * k.rgb; trans *= 1.0 - k.a; }
        p = q;
    }
    dir = v;
    return vec4(sum, trans);
}

// 찍은 화면 자리로: 우주선 기준 점 → 0~1 (z = 거리)
vec3 onScreen(vec3 q) { vec4 c = Fwd * vec4(q - Cam.xyz, 1.0); return vec3(c.xy / c.w * 0.5 + 0.5, c.w); }
float segment(vec2 p, vec2 a, vec2 b, out float k) { vec2 d = b - a; k = clamp(dot(p - a, d) / max(dot(d, d), 1e-9), 0.0, 1.0); return length(p - a - d * k); }

#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 산소가 떨어짐: 보던 화면의 불이 하나씩 꺼지고, 캄캄한 식당을 카메라가 떠서 지나감. 빛은 천장 창으로 들어오는 별빛뿐이고 사람과 물건이 떠다님
// 식당은 찍어 둔 그림(색, 면의 방향, 거리)이라 카메라가 조금 움직여도 거리에 맞게 다시 놓음
uniform sampler2D TexA;     // 식당 색
uniform sampler2D TexB;     // 면의 방향
uniform sampler2D TexC;     // 거리
uniform sampler2D TexD;     // 장면 직전 화면
uniform sampler2D TexE;     // 스킨 다섯 장

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

int who = 0;
vec4 skinAt(ivec2 p) { return texelFetch(TexE, ivec2(p.x + who * 64, p.y), 0); }
#include <jurumarble_ui:body.glsl>

const float CUT = 2.3, SIZE = 1.8 / 32.0, TOP = 12.0;
const vec3 MID = vec3(95.0, TOP, 26.0), SUN = normalize(vec3(0.34, 0.86, -0.38));      // 천장 창 가운데, 빛이 오는 쪽
const int THINGS = 22;

float T0;       // 장면이 바뀐 뒤 지난 시간
int N;
vec3 pos[5]; mat3 mat[5];

// 천장 창 무늬: 십자 기둥이 가로지르는 팔각 창
float window(vec2 p) {
    vec2 a = abs(p - MID.xz);
    float f = smoothstep(0.85, 1.15, a.x) * smoothstep(0.85, 1.15, a.y) * smoothstep(6.1, 5.6, a.x) * smoothstep(6.1, 5.6, a.y) * smoothstep(8.8, 8.2, a.x + a.y);
    return f;
}
float shaft(vec3 q) { float k = (TOP - q.y) / SUN.y; return k < 0.0 ? 0.0 : window(q.xz + SUN.xz * k); }

void pose() {
    N = int(S.y + 0.5);
    for (int i = 0; i < 5; i++) {
        float f = float(i), t = T0;
        vec3 a;
        if (i == 0) {           // 마지막에 카메라 앞으로 다가와 얼굴이 보임
            float k = ease(1.2, 6.8, t);
            pos[0] = mix(vec3(94.2, 8.6, 29.0), vec3(95.75, 8.45, 33.1), k); a = vec3(0.30 - 0.25 * k, 2.9 - 2.65 * k, -0.5 + 0.75 * k);
        }
        else if (i == 1) { pos[1] = vec3(91.6 + 0.05 * t, 9.5 + 0.05 * t, 29.0); a = vec3(-1.0 + 0.05 * t, 0.9 + 0.10 * t, 0.5); }
        else if (i == 2) { pos[2] = vec3(98.2, 8.5 + 0.08 * t, 29.6 - 0.05 * t); a = vec3(0.5, -0.8 - 0.08 * t, -0.9 + 0.06 * t); }
        else if (i == 3) { pos[3] = vec3(94.6 - 0.04 * t, 10.6, 26.3); a = vec3(1.2 + 0.06 * t, 2.2, 0.3 + 0.05 * t); }
        else { pos[4] = vec3(92.6, 6.9 + 0.04 * t, 32.0); a = vec3(-0.4, 0.5 - 0.09 * t, 1.5 + 0.04 * t); }
        mat[i] = transpose(turn(a));
    }
}

// 떠 있는 사람이 빛을 가림
float shade(vec3 q, int skip) {
    float s = 1.0;
    for (int i = 0; i < N; i++) {
        if (i == skip) continue;
        vec3 o = pos[i] - q; float k = dot(o, SUN); if (k < 0.0) continue;
        vec3 up = transpose(mat[i])[1], d = SUN * k - o; float h = clamp(dot(d, up), -0.75, 0.7);
        s *= smoothstep(0.16, 0.16 + 0.22 + 0.04 * k, length(d - up * h));
    }
    return s;
}

// 사람 하나. 돌려주는 값 = 거리 (안 닿으면 -1)
float person(int id, vec3 ro, vec3 rd, out vec3 alb, out vec3 nor) {
    vec3 o = ro - pos[id]; float b = dot(o, rd), c = dot(o, o) - 1.2;
    if (b * b < c || -b + 1.2 < 0.0) return -1.0;
    who = id; bool slim = texelFetch(TexE, ivec2(id * 64, 0), 0).r > 0.5; float arm = slim ? 3.0 : 4.0, best = 1e9, t = T0 * 0.55 + float(id) * 2.1;
    vec3 r0 = mat[id] * o / SIZE, d0 = mat[id] * rd / SIZE;
    for (int i = 0; i < 6; i++) {
        vec3 ctr, h, piv, ang; vec2 uv, uv2;
        if (i == 0) { ctr = vec3(0, 12, 0); h = vec3(4); uv = vec2(0); uv2 = vec2(32, 0); piv = vec3(0, 8, 0); ang = vec3(-0.28 + 0.08 * sin(t), 0.15 * sin(t * 0.7), 0.16 * sin(t * 0.8 + 1.0)); }
        else if (i == 1) { ctr = vec3(0, 2, 0); h = vec3(4, 6, 2); uv = vec2(16, 16); uv2 = vec2(16, 32); piv = vec3(0); ang = vec3(0); }
        else if (i == 2) { ctr = vec3(-4.0 - arm * 0.5, 2, 0); h = vec3(arm * 0.5, 6, 2); uv = vec2(40, 16); uv2 = vec2(40, 32); piv = vec3(-5, 6, 0); ang = vec3(-0.95 + 0.16 * sin(t), 0, -0.55 + 0.12 * sin(t * 1.2)); }
        else if (i == 3) { ctr = vec3(4.0 + arm * 0.5, 2, 0); h = vec3(arm * 0.5, 6, 2); uv = vec2(32, 48); uv2 = vec2(48, 48); piv = vec3(5, 6, 0); ang = vec3(-1.25 + 0.16 * sin(t + 1.0), 0, 0.70 + 0.12 * sin(t * 1.1 + 2.0)); }
        else if (i == 4) { ctr = vec3(-2, -10, 0); h = vec3(2, 6, 2); uv = vec2(0, 16); uv2 = vec2(0, 32); piv = vec3(-2, -4, 0); ang = vec3(0.30 + 0.12 * sin(t), 0, -0.14); }
        else { ctr = vec3(2, -10, 0); h = vec3(2, 6, 2); uv = vec2(16, 48); uv2 = vec2(0, 48); piv = vec3(2, -4, 0); ang = vec3(-0.18 - 0.12 * sin(t + 0.7), 0, 0.12); }
        mat3 m = transpose(turn(ang)); vec3 r = m * (r0 - piv) + piv, q = m * d0, n; vec4 k;
        for (int l = 0; l < 2; l++) {
            float z = box(r, q, ctr, h, l == 0 ? 0.0 : i == 0 ? 0.5 : 0.25, l == 0 ? uv : uv2, h * 2.0, k, n);
            if (z >= 0.0 && z < best && (l == 0 || k.a > 0.5)) { best = z; alb = k.rgb; nor = transpose(mat[id]) * (transpose(m) * n); }
        }
    }
    return best > 1e8 ? -1.0 : best;
}

// 떠다니는 물건: 종이, 소주잔, 술 방울
float thing(int i, vec3 ro, vec3 rd, float far, out vec3 alb, out vec3 nor, out float gloss) {
    vec3 h = hash33(vec3(float(i) * 1.37 + 3.0, 5.1, 9.7)), at = vec3(95.0 + (h.x - 0.5) * 13.0, 6.3 + h.y * 4.6 + 0.05 * T0, 22.5 + h.z * 13.5);
    at += 0.12 * sin(vec3(0.31, 0.43, 0.37) * T0 + h * 6.28);
    int kind = i % 3; vec3 half3 = kind == 0 ? vec3(0.15, 0.004, 0.21) : vec3(0.06, 0.08, 0.06); float rad = kind == 2 ? 0.018 + 0.026 * h.x * h.x : length(half3);
    vec3 o = ro - at; float b = dot(o, rd), c = dot(o, o) - rad * rad, q = b * b - c;
    if (q < 0.0 || b > 0.0 || -b - rad > far) return -1.0;
    if (kind == 2) { float z = -b - sqrt(q); nor = normalize(o + rd * z); alb = vec3(0.55, 0.42, 0.22); gloss = 1.0; return z; }
    mat3 m = transpose(turn(h.zxy * 6.28 + (h - 0.5) * 0.9 * T0)); vec3 r = m * o, d = m * rd, inv = 1.0 / d, t0 = (-half3 * sign(d) - r) * inv, t1 = (half3 * sign(d) - r) * inv;
    float n = max(max(t0.x, t0.y), t0.z), f = min(min(t1.x, t1.y), t1.z);
    if (n > f || n < 0.0) return -1.0;
    nor = -sign(d) * step(t0.yzx, t0.xyz) * step(t0.zxy, t0.xyz);
    vec3 p = r + d * n;
    if (kind == 0) { alb = vec3(0.86, 0.84, 0.78) * (abs(fract(p.z * 17.0) - 0.5) < 0.16 && abs(p.x) < 0.11 ? 0.45 : 1.0); gloss = 0.0; }
    else { alb = p.y > 0.05 && abs(nor.y) < 0.5 ? vec3(0.75, 0.85, 0.80) : vec3(0.38, 0.52, 0.47); gloss = 0.7; }
    nor = transpose(m) * nor;
    return n;
}

const vec3 COLD = vec3(0.60, 0.76, 1.0);

vec3 light(vec3 q, vec3 n, vec3 rd, vec3 alb, float gloss, int skip) {
    float lit = shaft(q + n * 0.02) * max(dot(n, SUN), 0.0); if (lit > 0.001) lit *= shade(q + n * 0.02, skip);
    float d = length((q - vec3(93.5, 5.2, 29.0)) * vec3(1, 0.8, 1));                                       // 바닥에 떨어진 빛이 번진 것
    float amb = 0.030 + 0.40 / (1.0 + d * d * 0.07) * (0.35 + 0.65 * max(dot(n, normalize(vec3(93.5, 5.2, 29.0) - q)), 0.0)) * 0.42;
    vec3 c = alb * COLD * (lit * 2.1 + amb * 1.25);
    c += alb * vec3(1.0, 0.10, 0.05) * 0.07 * (0.5 + 0.5 * sin(T0 * 1.6)) * max(dot(n, normalize(vec3(112, 9, 26) - q)), 0.0);      // 멀리 남은 비상등
    float rim = pow(1.0 - max(dot(n, -rd), 0.0), 3.0);
    if (gloss > 0.95) return mix(vec3(0.9, 0.70, 0.42), COLD, 0.45) * (0.16 + 0.8 * smoothstep(0.3, -0.9, dot(n, SUN)) + 0.7 * rim) * (0.30 + shaft(q)) + COLD * 5.0 * pow(max(dot(reflect(rd, n), SUN), 0.0), 60.0);
    if (gloss > 0.0) c += COLD * gloss * (pow(max(dot(reflect(rd, n), SUN), 0.0), 40.0) * (0.4 + 4.0 * shaft(q)) + 0.35 * rim);
    if (skip >= 0 && skip < 9) c = alb * vec3(0.80, 0.88, 1.0) * (lit * 1.7 + amb + 0.06 + 0.30 * max(dot(n, normalize(vec3(0.25, -0.15, 0.9))), 0.0)) + COLD * rim * (0.05 + 0.4 * shaft(q) * max(dot(n, SUN) + 0.6, 0.0));
    else if (skip >= 0) c += COLD * rim * (0.05 + 0.65 * shaft(q) * max(dot(n, SUN) + 0.5, 0.0));
    return c;
}

vec3 room(vec2 c) {
    T0 = T.x - CUT; pose();
    float k = T0 / (T.y - CUT), jit = hash21(gl_FragCoord.xy + fract(T.x) * 61.0);
    vec3 ro = mix(vec3(98.9, 6.1, 39.6), vec3(96.2, 8.2, 35.4), smoothstep(-0.15, 1.1, k)) + 0.05 * sin(vec3(0.7, 0.9, 0.5) * T0);
    vec3 at = mix(vec3(95.0, 8.9, 26.0), vec3(95.2, 8.9, 26.0), k), f = normalize(at - ro); float roll = mix(-0.15, 0.06, smoothstep(0.0, 1.0, k));
    vec3 r = normalize(cross(f, vec3(sin(roll), cos(roll), 0))), u = cross(r, f), rd = normalize(f * 1.45 + r * c.x * T.z + u * c.y);

    // 찍어 둔 식당에서 빛이 닿는 자리 찾기
    vec2 size = vec2(textureSize(TexC, 0)), uv = vec2(0); float s = 0.35, last = 0.0, far = 60.0; bool hit = false, sky = false;
    for (int i = 0; i < 56; i++) {
        vec3 p = onScreen(ro + rd * s); uv = p.xy; vec3 e = texelFetch(TexC, ivec2(clamp(uv, 0.0, 0.9999) * size), 0).rgb;
        float w = e.r > 0.99 ? 900.0 : unpackFar(e);
        if (p.z > 0.0 && length(ro + rd * s - Cam.xyz) > w) { hit = true; break; }
        last = s; s *= 1.10; if (s > 70.0) break;
    }
    if (hit) {
        for (int i = 0; i < 7; i++) {
            float m = 0.5 * (last + s); vec3 p = onScreen(ro + rd * m), e = texelFetch(TexC, ivec2(clamp(p.xy, 0.0, 0.9999) * size), 0).rgb;
            if (length(ro + rd * m - Cam.xyz) > (e.r > 0.99 ? 900.0 : unpackFar(e))) s = m; else last = m;
        }
        uv = onScreen(ro + rd * s).xy; far = s;
    } else sky = true;

    vec3 q = ro + rd * far, n, alb, col; float gloss = 0.0; int skip = -1;
    if (hit) {
        n = normalize(texelFetch(TexB, ivec2(clamp(uv, 0.0, 0.9999) * size), 0).rgb * 2.0 - 1.0);
        alb = pow(texture(TexA, uv).rgb * 1.7, vec3(1.7)); float lum = dot(alb, vec3(0.33)); alb *= min(1.0, 0.75 / max(lum, 0.001)); gloss = n.y > 0.8 ? 0.05 : 0.0;
    }
    vec3 a, b; float g;
    for (int i = 0; i < N; i++) { float z = person(i, ro, rd, a, b); if (z > 0.0 && z < far) { far = z; alb = pow(a, vec3(1.5)) + 0.01; n = b; skip = i; hit = true; sky = false; gloss = 0.0; } }
    for (int i = 0; i < THINGS; i++) { float z = thing(i, ro, rd, far, a, b, g); if (z > 0.0 && z < far) { far = z; alb = a; n = b; gloss = g; skip = 9; hit = true; sky = false; } }
    if (sky) col = (stars(rd, 0.0016) * 1.3 + nebula(rd, vec3(0.06, 0.14, 0.30), vec3(0.22, 0.07, 0.26)) * 1.1) + vec3(0.01, 0.015, 0.03);
    else col = light(ro + rd * far, n, rd, alb, gloss, skip);

    // 빛줄기: 창 무늬 그대로 먼지 속에 보임
    float fog = 0.0, end = min(far, 30.0), st = end / 22.0;
    for (int i = 0; i < 22; i++) {
        vec3 p = ro + rd * st * (float(i) + jit); if (p.y > TOP) continue;
        float w = shaft(p); if (w > 0.01) fog += w * shade(p, -1) * (0.6 + 0.8 * noise3(p * 0.9 + vec3(0.1, -0.05, 0.07) * T0)) * st;
    }
    col += COLD * fog * 0.026 * (1.0 + 1.6 * pow(max(dot(rd, SUN), 0.0), 3.0));
    // 얼어붙은 숨: 빛 속에서 반짝이는 알갱이
    for (int i = 0; i < 5; i++) {
        float z = 1.6 + float(i) * 2.1; if (z > far) break;
        vec3 p = ro + rd * z; vec2 w = vec2(dot(p, r), dot(p, u)) * 3.2 + float(i) * 7.3 + vec2(0.06, 0.11) * T0, id = floor(w), o = fract(w) - 0.2 - 0.6 * vec2(hash21(id), hash21(id + 9.0));
        float big = hash21(id + 13.0), sz = (0.010 + 0.0035 * z) * (0.5 + 0.9 * big * big); col += COLD * step(0.62, hash21(id + 3.0)) * (0.25 + 0.75 * big) * exp(-dot(o, o) / (sz * sz)) * (0.03 + 0.9 * shaft(p)) * (0.5 + 0.5 * sin(T0 * 2.0 + 40.0 * hash21(id + 5.0)));
    }
    return col * ease(0.0, 1.5, T0);
}

void main() {
    float t = T.x; vec2 c = texCoord * 2.0 - 1.0; vec3 col;
    if (t < CUT) {
        // 몸이 떠오르며 화면이 기울고, 멀리 있는 불부터 하나씩 꺼짐
        float k = ease(0.1, CUT + 0.4, t), a = 0.10 * k; vec2 q = rot(a) * (c * vec2(T.z, 1.0)) * (0.94 - 0.10 * k) / vec2(T.z, 1.0) + vec2(0.02 * sin(t), 0.05 * k) * k;
        col = pow(texture(TexD, clamp(q * 0.5 + 0.5, 0.0, 1.0)).rgb, vec3(1.8));
        float r = length(c * vec2(0.75, 1.0)), on = 0.0;
        for (int i = 0; i < 3; i++) {          // 가운데(먼 곳), 중간, 가장자리(가까운 곳) 불이 차례로
            float a0 = float(i) * 0.40, in0 = i == 0 ? 1.0 : smoothstep(a0 - 0.22, a0 + 0.22, r), out0 = i == 2 ? 0.0 : smoothstep(a0 + 0.18, a0 + 0.62, r), dt = t - (i == 0 ? 0.35 : i == 1 ? 0.9 : 1.5);
            on += max(in0 - out0, 0.0) * (dt < 0.0 ? 1.0 : dt < 0.18 ? step(0.5, hash11(floor(dt * 28.0) + float(i) * 7.0)) * 0.7 : 0.0);
        }
        on = min(on, 1.0);
        float grey = dot(col, vec3(0.3, 0.55, 0.15));
        vec3 dead = vec3(0.30, 0.42, 0.62) * grey * 0.10 * smoothstep(CUT - 0.05, CUT - 0.75, t);
        col = mix(dead, mix(col, vec3(grey), 0.25), on);
        fragColor = vec4(pow(max(col, 0.0), vec3(1.0 / 1.8)), 1.0);
        return;
    }
    col = room(c);
    col *= 1.0 - 0.34 * dot(c, c) * 0.5;
    fragColor = vec4(grade(col * 1.25) + (hash21(gl_FragCoord.xy + 3.0) - 0.5) / 255.0, 1.0);
}

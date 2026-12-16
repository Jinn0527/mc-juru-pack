#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 게임 시작: 별이 박힌 공간이 책처럼 접히고, 우주선이 접힌 틈을 뚫고 블랙홀이 있는 다른 우주로 나옴
uniform sampler2D TexA;     // 찍은 우주선: 색 + 조각 번호
uniform sampler2D TexB;     // 면의 방향
uniform sampler2D TexC;     // 거리

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const float JUMP = 3.5;
const vec3 MID = vec3(90, 9, 51);
const vec3 HOLE = normalize(vec3(0.84, 0.00, -0.47));       // 새 우주에서 블랙홀이 보이는 쪽

vec3 farSky(vec3 d, float streak) {
    vec3 bent = d; vec4 k = vec4(0, 0, 0, 1);
    vec3 fw = HOLE, up = normalize(vec3(0.16, 1.0, 0.20)), side = normalize(cross(up, fw)); up = cross(fw, side);
    if (dot(d, HOLE) > 0.86) {
        mat3 m = mat3(side, up, fw);
        vec3 r = transpose(m) * d, e = vec3(0, 3.2, -34.0);
        k = hole(e, normalize(r + vec3(0, -0.094, 0)), T.x, bent); bent = m * (bent - vec3(0, -0.094, 0) * k.a); bent = normalize(bent);
    }
    vec3 s = vec3(0);
    if (streak < 0.004) s = stars(bent, 0.0011);
    else for (int i = 0; i < 12; i++) s += stars(normalize(bent + vec3(1, -0.05, 0) * streak * (float(i) / 12.0)), 0.0016) * 0.22;   // 별이 선으로
    s += nebula(bent, vec3(0.02, 0.26, 0.34), vec3(0.42, 0.10, 0.26)) * 0.9;
    return k.rgb * 1.15 + k.a * s;
}

// 접히는 종이(공간)에 찍힌 별과 그물. a = 접힌 줄에서 떨어진 거리
vec3 page(float a, float y, float side, float rush, float lit, float px) {
    vec2 p = vec2(a, y + 400.0 * side);
    vec3 c = vec3(0);
    for (int l = 0; l < 3; l++) {
        float n = 16.0 * pow(1.7, float(l)); vec2 q = p / n; q.x = (q.x + rush * 3.0) / (1.0 + rush * 9.0);
        vec2 id = floor(q), f = fract(q) - 0.5; vec3 h = hash33(vec3(id, side * 3.0 + float(l)));
        if (h.x > 0.42) continue;
        vec2 o = (f - (h.yz - 0.5) * 0.7) * n; o.x *= mix(1.0, 0.10, sat(rush * 1.5)) * (1.0 + rush * 9.0);
        float w = max(px * 1.1, 0.35 + 0.5 * h.z);
        c += mix(vec3(0.7, 0.82, 1.0), vec3(1.0, 0.82, 0.6), step(0.7, h.y)) * exp(-dot(o, o) / (w * w)) * (0.5 + 2.0 * h.z * h.z);
    }
    float neb = fbm3(vec3(p * 0.012, side * 5.0), 5), neb2 = fbm3(vec3(p * 0.02 + 40.0, side), 4);
    c += vec3(0.03, 0.10, 0.26) * pow(sat(neb * 2.0 - 0.6), 2.0) * 1.6 + vec3(0.17, 0.05, 0.28) * pow(sat(neb2 * 2.0 - 0.75), 2.0) * 1.8;
    vec2 g = abs(fract(p / 22.0) - 0.5) * 22.0; g = 11.0 - g;                        // 공간의 그물
    float w = max(px, 0.10);
    float line = exp(-pow(g.x / w, 2.0)) + exp(-pow(g.y / w, 2.0)), soft = exp(-g.x * 0.9) + exp(-g.y * 0.9);
    c += vec3(0.20, 0.62, 1.0) * (line * 0.55 + soft * 0.06) * lit;
    return c;
}

void main() {
    float t = T.x, jitter = hash21(gl_FragCoord.xy);
    vec2 c = texCoord * 2.0 - 1.0;
    float after = t - JUMP, go = ease(2.3, JUMP, t), rumble = (0.25 * ease(0.9, JUMP, t) * step(after, 0.0) + exp(-max(after, 0.0) * 3.5) * step(0.0, after)) * S.w;
    c += (vec2(noise2(vec2(t * 30.0, 2.0)), noise2(vec2(t * 30.0, 8.0))) - 0.5) * 0.05 * rumble;
    float zoom = min(1.0, S.z * (after < 0.0 ? 1.36 - 0.12 * go : 1.28 + 0.08 * ease(0.0, 2.2, after)));
    vec2 uv = 0.5 + 0.5 * c * zoom * vec2(T.z / Cam.w, 1.0) + vec2(0.0, 0.03);
    vec3 ray = normalize(placeAt(uv, 0.01)), col, o = Cam.xyz;
    vec2 asp = vec2(Cam.w, 1.0), q = uv * asp;

    if (after < 0.0) {
        float fold = ease(0.85, 2.7, t), th = fold * 1.36, X = mix(330.0, 120.0, pow(go, 2.0)), gap = 0.4 * ease(2.1, 2.5, t) + 26.0 * pow(go, 3.0);
        vec3 hit = vec3(1e9); float best = 1e9, pa = 0.0, ps = 0.0, py = 0.0;
        for (int i = 0; i < 2; i++) {                   // 접힌 두 쪽
            float s = i == 0 ? 1.0 : -1.0; vec2 dir = vec2(-sin(th), s * cos(th)), nn = vec2(dir.y, -dir.x), oo = vec2(o.x - X, o.z - MID.z), dd = ray.xz;
            float k = -dot(oo, nn) / dot(dd, nn); vec2 p = oo + dd * k; float a = dot(p, dir);
            if (k > 0.0 && a > -0.01 && k < best) { best = k; pa = a; ps = s; py = o.y + ray.y * k; }
        }
        vec3 flat0 = stars(ray, 0.0011) + nebula(ray, vec3(0.03, 0.10, 0.26), vec3(0.17, 0.05, 0.28)) * 0.5;
        float lit = ease(0.75, 1.5, t) * (0.65 + 0.35 * sin(pa * 0.05 - t * 7.0));
        col = best < 1e8 ? mix(flat0, page(pa, py, ps, go * go, lit, best * 0.0012), ease(0.6, 1.1, t)) : flat0;
        if (best < 1e8 && gap > 0.0) {                  // 접힌 줄이 찢어지며 저쪽 우주가 보임
            float torn = gap * (0.75 + 0.5 * noise2(vec2(py * 0.06, t * 3.0)));
            float rim = exp(-abs(pa - torn) * 0.55) + 0.35 * exp(-abs(pa - torn) * 0.08);
            if (pa < torn) col = farSky(ray, 0.0) * 1.2;
            col += vec3(0.62, 0.86, 1.0) * rim * 2.2 * ease(2.0, 2.5, t);
        }
        if (best < 1e8) col += vec3(0.30, 0.62, 1.0) * exp(-pa * 0.05) * 0.5 * fold * lit;
    } else col = farSky(ray, 0.55 * exp(-after * 3.2));

    // 우주선
    float D = after < 0.0 ? 30.0 * go + 250.0 * pow(go, 4.0) : -34.0 * exp(-after * 2.4);
    vec3 a = onScreen(MID), b = onScreen(MID + vec3(D, 0, 0));
    float power = after < 0.0 ? ease(0.2, 1.0, t) * (0.5 + 1.8 * go) : 0.45 + 2.0 * exp(-after * 2.0);
    if (S.x > 0.5 && b.z > 1.0) {
        vec2 g = ((q - b.xy * asp) * (b.z / a.z) + a.xy * asp) / asp;
        if (all(greaterThan(g, vec2(0))) && all(lessThan(g, vec2(1)))) {
            ivec2 px = ivec2(g * vec2(textureSize(TexA, 0)));
            vec4 hull = texelFetch(TexA, px, 0);
            if (hull.a > 0.01) {
                vec3 n = normalize(texelFetch(TexB, px, 0).xyz * 2.0 - 1.0), alb = pow(texture(TexA, g).rgb, vec3(1.5)) * 2.4;
                vec3 key = after < 0.0 ? normalize(vec3(0.5, 0.75, 0.35)) : HOLE + vec3(0, 0.25, 0), kc = after < 0.0 ? vec3(0.62, 0.72, 0.95) : vec3(1.35, 0.78, 0.42);
                vec3 lum = vec3(0.13, 0.17, 0.27) + kc * max(dot(n, normalize(key)), 0.0);
                lum += vec3(0.35, 0.75, 1.0) * max(dot(n, vec3(after < 0.0 ? 1 : -1, 0.15, 0)), 0.0) * (after < 0.0 ? 1.6 * go : 2.0 * exp(-after * 2.0));
                col = mix(col, alb * lum, (after < 0.0 ? ease(0.35, 0.9, t) : 1.0));
            }
        }
        for (int i = 0; i < 2; i++) {                   // 엔진 불꽃
            vec3 e = vec3(-13.0, 8.0, i == 0 ? 25.0 : 77.0);
            vec3 u = onScreen(e), w = onScreen(e - vec3(6.0 + 14.0 * min(power, 1.8), 0, 0));
            u.xy = (u.xy - a.xy) * a.z / b.z + b.xy; w.xy = (w.xy - a.xy) * a.z / b.z + b.xy; u.z *= b.z / a.z;
            float k, d = segment(q, u.xy * asp, w.xy * asp, k), r = 6.2 * 0.5 * Fwd[1][1] / u.z * (1.0 + 0.6 * k);
            float f = exp(-pow(d / r, 2.0)) * (1.0 - k) * (0.85 + 0.15 * sin(t * 70.0 + float(i) * 2.0 + k * 20.0));
            col += (vec3(0.22, 0.60, 1.0) * f * 1.5 + vec3(0.9, 0.97, 1.0) * pow(f, 3.0) * 1.6 + vec3(0.12, 0.35, 0.8) * exp(-d / r * 0.6) * (1.0 - k) * 0.30) * min(power, 1.6);
        }
    }
    float flash = exp(-pow((t - JUMP) * (after < 0.0 ? 11.0 : 5.0), 2.0));
    vec2 ap = onScreen(vec3(mix(330.0, 120.0, go), 9, MID.z)).xy * asp;
    col += vec3(0.80, 0.92, 1.0) * (flash * 2.6 + flash * 0.02 / (abs(q.x - ap.x) + 0.01));
    col *= 1.0 - 0.22 * dot(c, c);
    fragColor = vec4(grade(col) + (jitter - 0.5) / 255.0, 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 원자로 폭발. 1) 빛이 벽을 꿰뚫어 뼈대만 남음 2) 밖에서 본 배: 금이 번지며 새는 빛, 잠깐의 어둠 3) 터지며 배가 조각남
uniform sampler2D TexA;     // 찍은 우주선: 색 + 조각 번호
uniform sampler2D TexB;     // 면의 방향 + 금까지 거리
uniform sampler2D TexC;     // 거리
uniform sampler2D TexD;     // 터지기 직전 내 화면
uniform sampler2D TexE;     // 그 화면의 면 방향

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const float CUT = 1.3, BANG = 3.0;

vec3 inside(vec2 uv, float t) {
    vec2 c = uv - 0.5;
    c += vec2(noise2(vec2(t * 34.0, 1.0)) - 0.5, noise2(vec2(t * 34.0, 9.0)) - 0.5) * 0.035 * S.w * ease(0.0, 1.2, t);
    uv = 0.5 + c * (1.0 - 0.10 * t);
    vec2 px = 1.3 / vec2(textureSize(TexE, 0));
    vec3 scene = texture(TexD, uv).rgb, n = texture(TexE, uv).xyz;
    float ink = 0.0;
    for (int i = 0; i < 4; i++) { vec2 o = (i < 2 ? vec2(1, 0) : vec2(0, 1)) * (i % 2 == 0 ? 1.0 : -1.0) * px; ink += length(texture(TexE, uv + o).xyz - n); }
    ink = smoothstep(0.12, 0.9, ink);
    float g = dot(scene, vec3(0.3, 0.6, 0.1)), k = ease(0.1, 0.75, t);
    vec3 hot = scene * (1.0 + 3.0 * k) + vec3(1.0, 0.42, 0.10) * k * (0.35 + g);                       // 달아오름
    vec3 xray = mix(vec3(1.0, 0.93, 0.82) - 0.22 * smoothstep(0.5, 0.0, g) - 0.12 * (n.y > 0.7 ? 1.0 : 0.0), vec3(0.20, 0.05, 0.02), ink);   // 벽이 비쳐 뼈대만
    return mix(mix(hot, xray, ease(0.45, 0.8, t)), vec3(1.0, 0.98, 0.94), ease(0.95, CUT - 0.05, t));
}

vec3 fire(float heat) { return mix(mix(vec3(0.10, 0.02, 0.01), vec3(1.0, 0.24, 0.04), sat(heat * 2.2)), vec3(1.0, 0.82, 0.52), sat(heat * 1.8 - 0.8)) * heat * heat * 6.0; }

void main() {
    float t = T.x;
    if (t < CUT || S.x < 0.5) { fragColor = vec4(inside(texCoord, min(t, CUT)), 1); return; }
    float dt = t - BANG, go = max(dt, 0.0), jitter = hash21(gl_FragCoord.xy);
    vec2 c = texCoord * 2.0 - 1.0;
    float hit = exp(-pow((go - 0.95) * 4.0, 2.0)) * step(0.0, dt), quake = (exp(-go * 2.2) * step(0.0, dt) + hit * 1.3 + 0.12 * ease(1.6, 2.8, t) * step(dt, 0.0)) * S.w;
    c += (vec2(noise2(vec2(t * 28.0, 3.0)), noise2(vec2(t * 28.0, 7.0))) - 0.5) * 0.09 * quake;
    c *= 1.0 + 0.10 * hit * (dot(c, c) - 0.6);                                   // 충격파가 화면을 지나감
    float zoom = min(1.0, S.z * (1.20 - 0.12 * ease(CUT, BANG, t) + 0.30 * (1.0 - exp(-go * 1.5))));   // 다가가다가 터지면 물러남
    vec2 uv = 0.5 + 0.5 * c * zoom * vec2(T.z / Cam.w, 1.0) + vec2(-0.015, -0.03);
    vec3 ray = normalize(placeAt(uv, 0.01));
    vec2 asp = vec2(Cam.w, 1.0), q = uv * asp;

    vec3 sky = stars(ray, 0.0011) + nebula(ray.zyx, vec3(0.03, 0.10, 0.20), vec3(0.14, 0.05, 0.16)) * 0.5, col = sky;
    float dist = 1e6, sparks = 0.0, pops = 0.0;

    // 배 조각들: 조각마다 화면에서 어디로 갔는지 거꾸로 찾아감
    float blast = 11.0 * exp(-go * 0.75) * step(0.0, dt);
    for (int i = 0; i < PIECES; i++) {
        vec3 at = piece(i), away = at - Boom.xyz;
        float far = length(away), late = max(0.0, go - far / 105.0), f = late <= 0.0 ? 0.0 : 1.0 - exp(-late * 0.85) + 0.22 * late;
        vec3 h = hash33(vec3(float(i) * 1.7, 4.0, 9.0)) - 0.5;
        vec3 move = (normalize(away + vec3(0, 3, 0)) + h * 0.9) * (16.0 + 34.0 * exp(-far / 55.0)) * f;
        vec3 a = onScreen(at), b = onScreen(at + move);
        pops += exp(-pow(length(q - b.xy * asp) * (7.0 + 60.0 * late), 2.0)) * smoothstep(0.0, 0.06, late) * exp(-late * 5.0) * 2.2;
        if (b.z < 4.0) continue;
        vec2 s = rot((h.x * 2.4) * f) * (q - b.xy * asp) * (b.z / a.z) + a.xy * asp;
        vec2 g = s / asp;
        if (any(lessThan(g, vec2(0))) || any(greaterThan(g, vec2(1)))) continue;
        ivec2 px = ivec2(g * vec2(textureSize(TexA, 0)));
        vec4 hull = texelFetch(TexA, px, 0);
        if (int(hull.a * 32.0 + 0.5) != i + 1) continue;
        hull.rgb = texture(TexA, g).rgb;
        float d = unpackFar(texelFetch(TexC, px, 0).rgb) * b.z / a.z;
        if (d > dist) continue;
        dist = d;
        vec4 nb = texelFetch(TexB, px, 0);
        vec3 n = normalize(nb.xyz * 2.0 - 1.0), p = Cam.xyz + ray * d, l = Boom.xyz + vec3(0, 6, 0) - p;
        float ll = length(l), face = max(dot(n, l / ll), 0.0), edge = nb.a * 12.0;
        vec3 alb = pow(hull.rgb, vec3(1.5)) * 2.4;
        col = alb * (vec3(0.12, 0.17, 0.28) + vec3(0.55, 0.62, 0.75) * max(dot(n, normalize(vec3(0.3, 0.8, -0.5))), 0.0)) * (1.0 - 0.55 * ease(2.5, 2.95, t) * step(dt, 0.0));
        col += alb * vec3(1.0, 0.55, 0.24) * blast * (face * 1.6 + 0.25) * 1500.0 / (500.0 + ll * ll);
        // 금이 원자로에서부터 번짐
        float spread = ease(1.55, 2.75, t) * 190.0, open = smoothstep(spread, spread - 26.0, length(p - Boom.xyz)) * (dt < 0.0 ? 1.0 : 1.0);
        float beat = 0.75 + 0.25 * sin(t * 21.0 + p.x * 0.3), line = exp(-edge * mix(5.0, 2.2, ease(2.2, 2.9, t)));
        float heat = dt < 0.0 ? open * beat * (1.0 - 0.85 * ease(2.72, 2.95, t)) : 1.5 * exp(-late * 0.55);
        col += (vec3(1.0, 0.42, 0.10) * line * 2.6 + vec3(1.0, 0.85, 0.6) * exp(-edge * 11.0) * 2.5) * heat;
    }

    // 원자로 둘레에서 새는 빛 → 안으로 빨려 들었다가 터짐
    vec3 core = onScreen(Boom.xyz + vec3(0, 5, 0));
    float rr = length(q - core.xy * asp), draw = ease(2.55, 2.95, t);
    if (dt < 0.0) col += vec3(1.0, 0.5, 0.18) * ease(1.5, 2.6, t) * (0.020 * (1.0 - draw) / (rr * rr + 0.012) + draw * 0.0008 / (rr * rr + 0.0003));
    else {
        // 불덩이: 세상 안의 공간을 따라가며 쌓음 (앞에 있는 조각은 가림)
        float R = 7.0 + 50.0 * (1.0 - exp(-go * 1.25)) + 3.0 * go, dens = 1.25 * exp(-go * 0.55);
        vec3 o = Cam.xyz - Boom.xyz - vec3(0, 4, 0);
        float B = dot(o, ray), C = dot(o, o) - R * R * 1.35, D = B * B - C;
        if (D > 0.0) {
            float near = max(0.0, -B - sqrt(D)), end = min(dist, -B + sqrt(D)), st = (end - near) / 20.0, tr = 1.0;
            vec3 sum = vec3(0);
            if (st > 0.0) for (int i = 0; i < 20; i++) {
                vec3 p = o + ray * (near + (float(i) + jitter) * st);
                float r = length(p) / R;
                vec3 w = p / R * 2.6 + vec3(0, -go * 0.25, 3.0);
                float f = fbm3(w + 0.7 * noise3(w * 1.7 + go * 0.5), 4), k = smoothstep(0.02, 0.35, f * 1.5 - r * 0.95 + 0.12) * dens;
                if (k <= 0.001) continue;
                float heat = sat((1.15 - r) * (0.55 + f) * exp(-go * 0.55) * 1.7);
                float a = 1.0 - exp(-k * st * 0.16);
                sum += tr * a * (fire(heat) + vec3(0.025, 0.02, 0.022));
                tr *= 1.0 - a;
                if (tr < 0.02) break;
            }
            col = col * tr + sum;
        }
        // 납작하게 퍼지는 고리
        vec3 up = normalize(vec3(0.22, 1.0, -0.16)), oo = Cam.xyz - Boom.xyz;
        float hitAt = -dot(oo, up) / dot(ray, up), W = 4.0 + go * 118.0;
        if (hitAt > 0.0 && hitAt < dist) {
            vec3 p = oo + ray * hitAt; float r = length(p), wob = noise2(vec2(atan(p.z, p.x) * 9.0, go * 2.0));
            float band = exp(-pow((r - W) / (1.6 + go * 3.0), 2.0)) + 0.28 * smoothstep(W * 0.55, W, r) * step(r, W);
            col += mix(vec3(0.45, 0.72, 1.0), vec3(1.0, 0.62, 0.32), wob) * band * (0.55 + 0.7 * wob) * 2.6 * exp(-go * 0.85);
        }
        // 튀는 불똥
        for (int i = 0; i < 46; i++) {
            vec3 h = hash33(vec3(float(i), 3.3, 8.1)), v = normalize(h - 0.5) * (30.0 + 110.0 * h.x * h.y);
            vec3 a = onScreen(Boom.xyz + v * (1.0 - exp(-go * 0.9)) * 1.3), b = onScreen(Boom.xyz + v * (1.0 - exp(-max(0.0, go - 0.10) * 0.9)) * 1.3);
            if (a.z < 2.0 || b.z < 2.0) continue;
            float k, d = segment(q, b.xy * asp, a.xy * asp, k);
            sparks += exp(-pow(d * 620.0, 1.3)) * k * (0.4 + h.z);
        }
        col += vec3(1.0, 0.62, 0.28) * (sparks * 3.0 * exp(-go * 0.6) + pops * 1.4);
        float flash = exp(-go * 8.0), streak = exp(-abs(q.y - core.y) * 120.0) * exp(-abs(q.x - core.x * asp.x) * 1.1);
        col += vec3(1.0, 0.86, 0.68) * (flash * 3.2 + 0.06 * exp(-go * 1.3) / (rr * rr + 0.03) * 0.5) + vec3(0.5, 0.72, 1.0) * streak * 2.2 * exp(-go * 2.0);
    }
    if (t < CUT + 0.35) col += vec3(1.0, 0.95, 0.88) * 1.8 * pow(1.0 - (t - CUT) / 0.35, 2.0);
    col *= 1.0 - 0.22 * dot(c, c);
    fragColor = vec4(grade(col) + (jitter - 0.5) / 255.0, 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 추방: 우주로 던져진 사람이 블랙홀로 떨어지며 길게 늘어남. 빛이 휘는 길을 한 걸음씩 따라감
uniform sampler2D TexA;     // 쫓겨난 사람의 스킨

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const float CUT = 3.1, GONE = 7.35;     // 장면이 바뀌는 때, 삼켜지는 때

struct Body { vec3 at; mat3 m; float size, stretch; vec3 pull; };     // m: 세상 → 몸
Body B;

mat3 turn(vec3 a) { mat3 x = mat3(1, 0, 0, 0, cos(a.x), sin(a.x), 0, -sin(a.x), cos(a.x)), y = mat3(cos(a.y), 0, -sin(a.y), 0, 1, 0, sin(a.y), 0, cos(a.y)), z = mat3(cos(a.z), sin(a.z), 0, -sin(a.z), cos(a.z), 0, 0, 0, 1); return z * y * x; }

// 상자 하나: 스킨 그림의 u,v 자리. 돌려주는 값 = 닿은 거리 (안 닿으면 -1)
float box(vec3 ro, vec3 rd, vec3 c, vec3 h, float grow, vec2 uv, vec3 px, out vec4 col, out vec3 nor) {
    vec3 b = h + grow, o = ro - c, inv = 1.0 / rd, t0 = (-b * sign(rd) - o) * inv, t1 = (b * sign(rd) - o) * inv;
    float n = max(max(t0.x, t0.y), t0.z), f = min(min(t1.x, t1.y), t1.z);
    col = vec4(0); nor = vec3(0);
    if (n > f || n < 0.0) return -1.0;
    nor = -sign(rd) * step(t0.yzx, t0.xyz) * step(t0.zxy, t0.xyz);
    vec3 p = (o + rd * n) / b * 0.5 + 0.5;      // 0~1, y 는 위로
    vec2 q;
    // 앞면은 +z. 스킨의 오른팔이 -x 쪽
    if (nor.z > 0.5) q = vec2(px.z, px.z) + vec2(p.x, 1.0 - p.y) * px.xy;
    else if (nor.z < -0.5) q = vec2(2.0 * px.z + px.x, px.z) + vec2(1.0 - p.x, 1.0 - p.y) * px.xy;
    else if (nor.x < -0.5) q = vec2(0, px.z) + vec2(p.z, 1.0 - p.y) * px.zy;
    else if (nor.x > 0.5) q = vec2(px.z + px.x, px.z) + vec2(1.0 - p.z, 1.0 - p.y) * px.zy;
    else if (nor.y > 0.5) q = vec2(px.z, 0) + vec2(p.x, p.z) * px.xz;
    else q = vec2(px.z + px.x, 0) + vec2(p.x, p.z) * px.xz;
    col = texelFetch(TexA, ivec2(clamp(uv + q, uv, uv + vec2(2.0 * (px.x + px.z), px.y + px.z) - 0.01)), 0);
    return n;
}

// 선분이 몸에 닿는지. 스킨 한 칸 = 1
bool person(vec3 a, vec3 b, out vec3 color) {
    color = vec3(0);
    vec3 d = b - a, o = a - B.at;
    float reach = B.size * 18.0 * B.stretch, k = clamp(-dot(o, d) / dot(d, d), 0.0, 1.0);
    if (length(o + d * k) > reach) return false;
    // 끌려가는 쪽으로 늘이고 옆은 가늘게
    float thin = pow(B.stretch, -0.42);
    vec3 oo = o / thin + B.pull * dot(o, B.pull) * (1.0 / B.stretch - 1.0 / thin), dd = d / thin + B.pull * dot(d, B.pull) * (1.0 / B.stretch - 1.0 / thin);
    vec3 ro = B.m * oo / B.size, rd = B.m * dd / B.size;
    float best = 1e9; vec4 c; vec3 n, nb = vec3(0), alb = vec3(0);
    float arm = S.y > 0.5 ? 3.0 : 4.0, t = T.x;
    for (int i = 0; i < 6; i++) {
        vec3 ctr, h, piv; vec2 uv, uv2; vec3 ang = vec3(0);
        if (i == 0) { ctr = vec3(0, 12, 0); h = vec3(4); uv = vec2(0, 0); uv2 = vec2(32, 0); piv = vec3(0, 8, 0); ang = vec3(0.25 * sin(t * 1.3), 0.3 * sin(t * 0.9), 0.12 * sin(t * 1.7)); }
        else if (i == 1) { ctr = vec3(0, 2, 0); h = vec3(4, 6, 2); uv = vec2(16, 16); uv2 = vec2(16, 32); piv = vec3(0); }
        else if (i == 2) { ctr = vec3(-4.0 - arm * 0.5, 2, 0); h = vec3(arm * 0.5, 6, 2); uv = vec2(40, 16); uv2 = vec2(40, 32); piv = vec3(-5, 6, 0); ang = vec3(-0.9 + 0.5 * sin(t * 2.9), 0, -1.25 + 0.35 * sin(t * 3.7)); }
        else if (i == 3) { ctr = vec3(4.0 + arm * 0.5, 2, 0); h = vec3(arm * 0.5, 6, 2); uv = vec2(32, 48); uv2 = vec2(48, 48); piv = vec3(5, 6, 0); ang = vec3(-1.2 + 0.5 * sin(t * 3.3 + 1.0), 0, 1.15 + 0.35 * sin(t * 3.1 + 2.0)); }
        else if (i == 4) { ctr = vec3(-2, -10, 0); h = vec3(2, 6, 2); uv = vec2(0, 16); uv2 = vec2(0, 32); piv = vec3(-2, -4, 0); ang = vec3(0.45 + 0.4 * sin(t * 2.6), 0, -0.22); }
        else { ctr = vec3(2, -10, 0); h = vec3(2, 6, 2); uv = vec2(16, 48); uv2 = vec2(0, 48); piv = vec3(2, -4, 0); ang = vec3(-0.35 - 0.4 * sin(t * 2.6 + 0.7), 0, 0.22); }
        mat3 m = transpose(turn(ang));
        vec3 r = m * (ro - piv) + piv, q = m * rd;
        for (int l = 0; l < 2; l++) {
            float z = box(r, q, ctr, h, l == 0 ? 0.0 : i == 0 ? 0.5 : 0.25, l == 0 ? uv : uv2, h * 2.0, c, n);
            if (z >= 0.0 && z <= 1.0 && z < best && (l == 0 || c.a > 0.5)) { best = z; alb = c.rgb; nb = normalize(transpose(B.m) * (transpose(m) * n)); }
        }
    }
    if (best > 1.0) return false;
    alb = pow(alb, vec3(1.45)) + 0.015;
    vec3 p = a + d * best, toHole = normalize(-p), v = normalize(a - b);
    float r = length(p), glow = clamp(26.0 / (r * r), 0.30, 3.0);
    float lit = max(dot(nb, normalize(toHole + vec3(0, 0.12, 0))), 0.0), wrap = max(dot(nb, toHole) * 0.5 + 0.5, 0.0);
    float rim = pow(1.0 - max(dot(nb, v), 0.0), 3.0) * wrap;
    color = alb * (vec3(1.0, 0.56, 0.26) * (lit * 1.9 + wrap * 0.35) * glow + vec3(0.62, 0.74, 1.0) * (0.05 + 0.95 * max(dot(nb, normalize(v + vec3(0.9, 0.9, 0.0))), 0.0)) * (T.x < CUT ? 0.85 : 0.75)) + vec3(1.0, 0.6, 0.3) * rim * (glow + 0.35) * 1.5;
    float red = smoothstep(3.4, 1.15, r);                                    // 가까울수록 붉어지며 사라짐
    color = mix(color, vec3(dot(color, vec3(0.5))) * vec3(1.6, 0.22, 0.05), red * 0.85) * smoothstep(1.02, 1.7, r);
    return true;
}

void main() {
    float t = T.x;
    vec2 uv = (texCoord * 2.0 - 1.0) * vec2(T.z, 1.0);
    bool near = t < CUT;
    vec3 ro, at;
    float zoom;
    if (near) {                                         // 가까이: 등 뒤로 블랙홀이 보이게 멀어짐
        float k = t / CUT;
        ro = vec3(1.2 + 0.25 * k, 2.35 + 0.1 * k, 21.0); at = ro + vec3(-0.06 + 0.02 * k, -0.075, -1.0); zoom = 1.45;
        B.at = ro + vec3(mix(0.55, 0.95, k), mix(-0.55, 0.12, ease(0.0, 1.0, k)), -mix(1.25, 3.3, pow(k, 1.2)));
        B.size = 0.034; B.stretch = 1.0 + 0.10 * k; B.m = transpose(turn(vec3(-0.35 + 0.55 * k, 0.45 - 0.9 * k, 0.5 * k - 0.15)));
    } else {                                            // 멀리: 고리를 스치듯 낮게, 몸이 나선으로 빨려 듦
        float k = (t - CUT) / (T.y - CUT), f = sat((t - CUT) / (GONE - CUT));
        float o = 0.35 + 0.16 * k;
        ro = vec3(sin(o) * 1.0, 0.155 + 0.05 * k, cos(o)) * mix(17.5, 15.0, k); at = vec3(0.9 - 0.9 * k, 0.1, 0); zoom = 1.5;
        float r = mix(8.6, 1.0, pow(f, 1.75)), a = 0.10 + 2.15 * pow(f, 2.4) + 3.2 * pow(f, 9.0);
        B.at = vec3(sin(a) * r, mix(1.75, 0.0, f * f), cos(a) * r);
        B.size = 0.072; B.stretch = 1.0 + 4.6 * pow(f, 3.0); B.m = transpose(turn(vec3(0.4 + f * 1.2, 1.2 + f * 2.2, -0.5 + f * 1.4)));
    }
    B.pull = normalize(-B.at);
    if (B.stretch > 1.3) {                              // 머리부터 끌려 들어가게 몸을 세움
        vec3 up = B.pull, side = normalize(cross(up, vec3(0.3, 1.0, 0.2))), fw = cross(side, up);
        float s = T.x * 1.1; mat3 w = mat3(side * cos(s) + fw * sin(s), up, fw * cos(s) - side * sin(s));
        mat3 q = transpose(w); float k = ease(1.3, 2.0, B.stretch);
        vec3 r1 = normalize(mix(transpose(B.m)[1], up, k)), r0 = normalize(cross(r1, transpose(B.m)[2] * (1.0 - k) + w[2] * k + 1e-3));
        B.m = transpose(mat3(r0, r1, cross(r0, r1)));
    }
    vec3 fw = normalize(at - ro), right = normalize(cross(fw, vec3(near ? 0.10 : -0.12, 1, 0))), up = cross(right, fw);
    vec3 rd = normalize(fw * zoom + right * uv.x + up * uv.y);

    float since = t - GONE, flare = 1.0 + (S.x > 0.5 && since > 0.0 ? 2.4 * exp(-since * 2.6) : 0.0);
    float wave = S.x > 0.5 && since > 0.0 ? 2.6 + since * 9.0 : -9.0;

    vec3 p = ro, v = rd, h3 = cross(p, v), sum = vec3(0);
    float h2 = dot(h3, h3), trans = 1.0, low = 1e9, haze = 0.0;
    bool fell = false;
    float jitter = hash21(gl_FragCoord.xy);
    for (int i = 0; i < 110; i++) {
        float r = length(p);
        if (r < 1.0) { fell = true; break; }
        if (r > 24.0 && dot(p, v) > 0.0) break;
        low = min(low, r);
        float st = max(0.035, (r - 0.9) * 0.16);
        if (abs(p.y) < 1.2 && r < 13.0) st = min(st, 0.10 + 0.55 * abs(p.y) + 0.015 * r);
        if (i == 0) st *= 0.5 + 0.5 * jitter;
        vec3 q = p + v * st;
        v = normalize(v - 1.5 * h2 * p / (r * r * r * r * r) * st);          // 빛이 휨
        vec3 skin;
        if (S.x > 0.5 && since < 0.0 && person(p, q, skin)) { sum += trans * skin; trans = 0.0; break; }
        if (p.y * q.y < 0.0) {
            vec3 c = mix(p, q, p.y / (p.y - q.y));
            vec4 k = disk(c, v, t, flare * (1.0 + 2.5 * exp(-pow((length(c.xz) - wave) * 1.1, 2.0))));
            sum += trans * k.rgb; trans *= 1.0 - k.a;
        }
        float rr = length(q.xz);                                             // 고리를 감싼 옅은 빛
        haze += trans * st * exp(-abs(q.y) * 5.0) * smoothstep(12.0, 3.0, rr) * smoothstep(1.6, 2.8, rr) / (rr * 0.8);
        if (trans < 0.02) break;
        p = q;
    }
    sum += vec3(1.0, 0.45, 0.16) * haze * 0.085 * flare;
    if (!fell && trans > 0.02) {
        float px = 2.0 / (zoom * float(textureSize(TexA, 0).y > 0 ? 720 : 720));
        sum += trans * (stars(v, px) + nebula(v, vec3(0.05, 0.11, 0.24), vec3(0.16, 0.05, 0.20)) * 0.55);
        sum += trans * vec3(1.0, 0.72, 0.45) * 0.10 * flare / pow(max(low - 1.42, 0.03) * 4.0, 1.3) * smoothstep(3.0, 1.5, low);   // 빛의 고리
    }
    sum *= 1.0 - 0.28 * dot(uv, uv) / (T.z * T.z + 1.0);
    if (!near) sum *= ease(0.0, 0.12, t - CUT + 0.02);
    fragColor = vec4(grade(sum) + (jitter - 0.5) / 255.0, 1.0);
}

#version 330
#extension GL_ARB_separate_shader_objects : require

// X-TEN: 화면 정중앙에 화살이 박혀 유리처럼 금이 퍼지고 → 조각들이 떨어져 나감
uniform sampler2D InSampler;
uniform sampler2D ClockSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) out vec4 fragColor;

const float CELL = 0.11;
const float FALL_AT = 1.5;

float decodeT(vec4 c) {
    vec3 b = floor(c.rgb * 255.0 + 0.5);
    return (b.r * 65536.0 + b.g * 256.0 + b.b) / 16.0;
}

vec2 hash2(vec2 p) {
    p = vec2(dot(p, vec2(127.1, 311.7)), dot(p, vec2(269.5, 183.3)));
    return fract(sin(p) * 43758.5453);
}

float hash1(vec2 p) {
    return fract(sin(dot(p, vec2(41.3, 289.1))) * 43758.5453);
}

// 가운데일수록 조각이 잘게: 반지름 방향으로 공간을 늘림
// 반환: (조각 id.xy, 금까지 거리[화면 단위])
vec3 voro(vec2 q) {
    float r = length(q);
    vec2 w = q * (0.9 / (0.22 + r)) / CELL;
    vec2 g = floor(w);
    vec2 f = w - g;
    float d1 = 9.0;
    float d2 = 9.0;
    vec2 best = g;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 o = vec2(float(i), float(j));
            vec2 rr = o + 0.1 + hash2(g + o) * 0.8 - f;
            float d = dot(rr, rr);
            if (d < d1) { d2 = d1; d1 = d; best = g + o; }
            else if (d < d2) { d2 = d; }
        }
    }
    float edge = (sqrt(d2) - sqrt(d1)) * 0.5 * CELL * (0.22 + r) / 0.9;
    return vec3(best, edge);
}

vec2 shardOffset(vec2 id, float ft) {
    float delay = hash1(id + 3.1) * 0.7;
    float tt = max(0.0, ft - delay);
    float drift = (hash1(id + 9.7) - 0.5) * 0.06;
    return vec2(drift * tt, -(1.7 * tt * tt + 0.05 * tt));
}

void main() {
    float start = decodeT(texelFetch(ClockSampler, ivec2(0, 0), 0));
    float now = decodeT(texelFetch(ClockSampler, ivec2(1, 0), 0));
    float t = mod(now - start + 24000.0, 24000.0) / 20.0;

    float aspect = OutSize.x / OutSize.y;
    vec2 uv = texCoord;
    float shake = exp(-t * 7.0) * 0.012;
    uv += vec2(sin(t * 90.0), cos(t * 77.0)) * shake;
    vec2 p = vec2((uv.x - 0.5) * aspect, uv.y - 0.5);
    float r = length(p);
    float spread = smoothstep(0.0, 0.25, t) * 1.8;
    float ft = t - FALL_AT;

    vec3 col = texture(InSampler, uv).rgb;
    if (r < spread) {
        vec3 v = vec3(0.0);
        vec2 q = p;
        bool found = false;
        if (ft <= 0.0) {
            v = voro(p);
            found = true;
        } else {
            for (int k = 0; k < 24; k++) {
                if (found) break;
                vec3 c = voro(p + vec2(0.0, float(k) * 0.06));
                vec2 qq = p - shardOffset(c.xy, ft);
                vec3 c2 = voro(qq);
                if (c2.x == c.x && c2.y == c.y) { v = c2; q = qq; found = true; }
            }
        }
        if (!found) {
            col = vec3(0.0);
        } else {
            vec2 id = v.xy;
            float edge = v.z;
            vec2 refr = (hash2(id + 5.0) - 0.5) * 0.010;
            vec2 suv = vec2(q.x / aspect + 0.5, q.y + 0.5) + refr;
            float ca = 0.004 * (1.0 - smoothstep(0.0, 0.02, edge));
            vec3 s = vec3(texture(InSampler, suv + vec2(ca, 0.0)).r,
                          texture(InSampler, suv).g,
                          texture(InSampler, suv - vec2(ca, 0.0)).b);
            s *= 0.82 + hash1(id) * 0.3;
            vec2 gd = normalize(hash2(id + 1.7) - 0.5 + 0.001);
            float glint = smoothstep(0.97, 1.0, sin(dot(q, gd) * 9.0 + hash1(id + 2.0) * 6.28 + t * 1.5));
            s += glint * 0.3;
            float w = 0.0015 + 0.0035 * (1.0 - smoothstep(0.0, 0.6, r));
            float line = 1.0 - smoothstep(w, w * 2.2, edge);
            float dark = 1.0 - smoothstep(w * 2.2, w * 4.5, edge);
            s = mix(s, s * 0.3, dark * 0.6);
            s = mix(s, vec3(1.0), line * 0.9);
            if (ft > 0.0) s *= 1.0 - smoothstep(0.0, 1.4, ft) * 0.5;
            col = s;
        }
    }
    float flash = exp(-t * 10.0);
    col = mix(col, vec3(1.0), flash * 0.85 * (1.0 - smoothstep(0.0, 0.9, r)));
    col = mix(col, vec3(0.95), (1.0 - smoothstep(0.0, 0.035, r)) * 0.8 * step(ft, 0.0));
    col *= 1.0 - 0.35 * smoothstep(0.4, 1.0, r);
    fragColor = vec4(col, 1.0);
}
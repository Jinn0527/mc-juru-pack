#version 330
#extension GL_ARB_separate_shader_objects : require

// 정전 손전등 + 산소 부족 때 서리는 김. 깊이로 그 점의 실제 자리를 되살려서 빛을 계산함
uniform sampler2D SceneSampler;
uniform sampler2D DepthSampler;
uniform sampler2D PreSampler;   // 팔을 그리기 전 화면

layout(std140) uniform Torch {
    mat4 Inverse;       // 화면 → 카메라 기준 자리
    mat4 Forward;       // 카메라 기준 자리 → 화면
    vec4 A;             // 어두움, 김, 시간, 빛 개수
    vec4 B;             // 가로세로 비율, 내 빛이 있는지, 남의 불빛 세기, 김 덩이 개수
    vec4 C;             // 산소 경보 세기, 경고등이 도는 각도, 카메라 x·z (14칸으로 나눈 나머지)
    vec4 D;             // 시야 제한 세기, 또렷한 거리, 안 보이는 거리, 사람·시체 수
    vec4 Pos[12];       // 카메라 기준 자리, 닿는 거리
    vec4 Dir[12];       // 방향, 세기
    vec4 Puff[24];      // 시체에서 나는 김: 자리, 크기
    vec4 Puff2[24];     // 짙기, 무늬
    vec4 Who[16];       // 멀리 있는 사람·시체: 발 자리, 멀어진 정도 0~1
    vec4 Who2[16];      // 굵기, 키
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 WARM = vec3(1.0, 0.94, 0.80);

vec3 place(vec2 uv, float depth) {
    vec4 p = Inverse * vec4(uv * 2.0 - 1.0, max(depth, 1e-6), 1.0);
    return p.xyz / p.w;
}

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

// 손전등 하나가 그 자리를 얼마나 비추는지: 가운데가 밝고 둘레에 옅은 고리
float beam(int i, vec3 p) {
    vec3 v = p - Pos[i].xyz;
    float d = length(v), c = dot(v / max(d, 1e-3), Dir[i].xyz);
    float core = smoothstep(0.950, 0.996, c), rim = smoothstep(0.885, 0.960, c) * 0.22;
    return (core + rim) * smoothstep(Pos[i].w, Pos[i].w * 0.35, d) / (1.0 + d * d / 40.0) * Dir[i].w;
}

// 깊이가 덜 꺾이는 쪽 이웃으로 벽이 보는 방향을 구함 (모서리에서 번지지 않게)
vec3 facing(vec3 p) {
    vec2 s = 1.0 / vec2(textureSize(DepthSampler, 0));
    vec3 r = place(texCoord + vec2(s.x, 0), texture(DepthSampler, texCoord + vec2(s.x, 0)).r) - p, l = p - place(texCoord - vec2(s.x, 0), texture(DepthSampler, texCoord - vec2(s.x, 0)).r);
    vec3 u = place(texCoord + vec2(0, s.y), texture(DepthSampler, texCoord + vec2(0, s.y)).r) - p, d = p - place(texCoord - vec2(0, s.y), texture(DepthSampler, texCoord - vec2(0, s.y)).r);
    vec3 n = cross(dot(r, r) < dot(l, l) ? r : l, dot(u, u) < dot(d, d) ? u : d);
    n /= max(length(n), 1e-9);
    return dot(n, p) > 0.0 ? -n : n;
}

// 비상 조명: 방이 붉게 가라앉고 경고등 빛이 벽 → 벽, 바닥을 돌며 훑음
vec3 alarm(vec3 color, vec3 p, float far) {
    float in_ship = smoothstep(130.0, 80.0, far), lum = dot(color, vec3(0.3, 0.59, 0.11));   // 창밖 우주는 그대로
    vec3 n = facing(p);
    vec2 d = vec2(cos(C.y), sin(C.y)), q = mod(p.xz + C.zw, 14.0) - 7.0;
    float r = length(q), flat_ = smoothstep(0.5, 0.8, abs(n.y));
    float wall = pow(max(dot(-n.xz, d), 0.0), 5.0);
    float ground = pow(max(dot(q / max(r, 0.01), d), 0.0), 7.0) * smoothstep(7.0, 3.0, r) * smoothstep(0.2, 1.5, r) * 0.8;
    float sweep = mix(wall, ground, flat_), pulse = 0.5 + 0.5 * cos(C.y);
    vec3 red = (lum * 0.8 + 0.2 * color.r) * vec3(1.0, 0.09, 0.06) * (0.70 + 0.16 * pulse) + color * 0.22;
    red += (lum * 1.15 + 0.035) * vec3(1.0, 0.16, 0.09) * sweep;
    red = mix(red, vec3(1.0, 0.30, 0.22) * (0.82 + 0.18 * pulse), smoothstep(0.78, 0.98, lum) * 0.8);   // 밝은 등은 붉은 등으로
    red += vec3(0.028, 0.002, 0.001) * (0.6 + 0.4 * pulse);
    return mix(color, red, C.x * in_ship);
}

vec2 onScreen(vec3 p) { vec4 c = Forward * vec4(p, 1.0); return clamp(c.xy / c.w * 0.5 + 0.5, 0.001, 0.999); }

// 멀리 있는 사람은 검은 실루엣이 됐다가, 더 멀면 양옆 배경으로 메워져서 사라짐
vec3 people(vec3 color, vec3 p) {
    for (int i = 0; i < int(D.w + 0.5); i++) {
        vec3 q = p - Who[i].xyz;
        float r = Who2[i].x, k = Who[i].w;
        if (q.y < 0.04 || q.y > Who2[i].y || dot(q.xz, q.xz) > r * r) continue;
        vec2 side = normalize(vec2(-Who[i].z, Who[i].x)) * (r + 0.35);
        vec3 c = vec3(Who[i].x, p.y, Who[i].z);
        float a = clamp(dot(q.xz, side) / dot(side, side) * 0.5 + 0.5, 0.0, 1.0);
        vec3 back = mix(texture(SceneSampler, onScreen(c - vec3(side.x, 0.0, side.y))).rgb, texture(SceneSampler, onScreen(c + vec3(side.x, 0.0, side.y))).rgb, a);
        return mix(color * mix(1.0, 0.035, smoothstep(0.0, 0.35, k)), back, smoothstep(0.55, 0.97, k));
    }
    return color;
}

void main() {
    vec3 scene = texture(SceneSampler, texCoord).rgb;
    vec3 p = place(texCoord, texture(DepthSampler, texCoord).r);
    float far = length(p);
    vec3 ray = p / max(far, 1e-4);
    int n = int(A.w + 0.5);
    vec3 gap = abs(scene - texture(PreSampler, texCoord).rgb);
    bool hand = max(gap.r, max(gap.g, gap.b)) > 0.003;
    if (D.x > 0.001) {
        if (!hand) {
            scene = people(scene, p);
            float away = smoothstep(D.y * 0.5, D.z * 1.05, far) * smoothstep(130.0, 80.0, far) * D.x * (1.0 - A.x);   // 절전: 내 둘레만 불이 켜짐
            float l = dot(scene, vec3(0.3, 0.59, 0.11));
            scene = mix(scene, mix(scene, vec3(l), 0.35) * vec3(0.36, 0.40, 0.46), away);
        }
    }
    vec3 color = scene;

    if (A.x > 0.001 || B.z > 0.001) {
        float light = 0.0, glow = 0.0;
        for (int i = 0; i < n; i++) light += beam(i, p);
        if (B.y > 0.5) light += 0.34 * smoothstep(3.6, 0.0, length(p - Pos[0].xyz)) * (0.45 + 0.55 * Dir[0].w);   // 꺼도 코앞은 조금   // 바로 곁은 어렴풋이

        float seg = min(far, 18.0), shift = hash(gl_FragCoord.xy);
        for (int i = B.y > 0.5 ? 1 : 0; i < n; i++) {
            float sum = 0.0;
            for (int k = 0; k < 10; k++) sum += beam(i, ray * seg * (float(k) + shift) / 10.0);   // 공기 중에 보이는 빛줄기
            glow += sum * seg / 10.0 * 0.014;
            vec3 to = Pos[i].xyz;
            float d = length(to);
            if (far > d - 0.45) {                                                                  // 벽에 안 가렸으면 전구가 반짝
                float off = length(cross(ray, to / d)) * step(0.0, dot(ray, to)) + step(dot(ray, to), 0.0);
                float face = max(0.0, dot(Dir[i].xyz, -to / d));
                float r = 0.012 + 0.05 / d;
                glow += (exp(-off * off / (r * r)) * 0.85 + exp(-off / (r * 3.2)) * 0.5 * face) * (0.22 + 0.78 * smoothstep(0.1, 0.95, face)) * Dir[i].w * 0.6 * smoothstep(16.0, 5.0, d);   // 멀면 안 보임
            }
        }
        if (hand) light = 0.11 + 0.10 * Dir[0].w;   // 내 손과 손전등은 어렴풋이
        vec3 lit = scene * (0.012 + min(light * 1.7, 0.95) * WARM);
        color = mix(scene, lit, A.x) + glow * B.z * WARM;
    }

    int m = int(B.w + 0.5);
    if (m > 0) {   // 시체에서 나는 김
        float clear = 1.0, at = 0.0, sum = 0.0;
        for (int i = 0; i < m; i++) {
            vec3 c = Puff[i].xyz;
            float t = dot(ray, c), r = Puff[i].w;
            if (t < 0.1) continue;
            vec3 off = (ray * t - c) / r;
            float d2 = dot(off, off);
            if (d2 > 3.0) continue;
            float wisp = 0.35 + 1.1 * noise(vec2(off.x - off.z, off.y) * 1.7 + Puff2[i].y);
            float a = Puff2[i].x * exp(-d2 * 1.5) * (1.0 - d2 / 3.0) * wisp * smoothstep(-r * 0.6, r * 0.8, far - t) * smoothstep(0.2, 0.8, t);
            clear *= 1.0 - min(a, 0.9);
            at += t * a; sum += a;
        }
        if (sum > 0.002) {
            vec3 near = vec3(0.0);
            for (int k = 0; k < 4; k++) near += texture(SceneSampler, texCoord + vec2(k < 2 ? -0.05 : 0.05, k % 2 == 0 ? -0.06 : 0.06)).rgb;
            float lum = dot(near * 0.25, vec3(0.3, 0.59, 0.11)) * 0.8 + 0.28, light = 0.0;
            if (A.x > 0.001) for (int i = 0; i < n; i++) light += beam(i, ray * at / sum);
            color = mix(color, lum * vec3(0.96, 0.98, 1.0) * mix(1.0, 0.03 + min(light * 1.3, 1.3), A.x), 1.0 - clear);
        }
    }

    if (A.y > 0.001) {   // 가장자리부터 김이 서림
        vec2 q = (texCoord - 0.5) * vec2(B.x, 1.0);
        float edge = length(q) / length(vec2(B.x, 1.0) * 0.5);
        float spot = noise(q * 7.0 + vec2(0.0, A.z * 0.04)) * 0.6 + noise(q * 19.0) * 0.4;
        float fog = smoothstep(1.02 - A.y * 0.92, 1.12 - A.y * 0.40, edge + (spot - 0.5) * 0.28);
        vec3 blur = vec3(0.0);
        for (int k = 0; k < 8; k++) {
            float a = 0.785 * float(k) + spot;
            blur += texture(SceneSampler, texCoord + vec2(cos(a) / B.x, sin(a)) * 0.016 * (k % 2 == 0 ? 1.0 : 0.55)).rgb;
        }
        blur /= 8.0;
        float lum = dot(color, vec3(0.3, 0.59, 0.11));
        color = mix(color, mix(blur * (A.x > 0.5 ? lum + 0.1 : 1.0), vec3(0.62, 0.70, 0.76), 0.30 + 0.12 * spot), fog * 0.85);
    }
    if (C.x > 0.001) color = alarm(color, p, far);
    fragColor = vec4(color, 1.0);
}

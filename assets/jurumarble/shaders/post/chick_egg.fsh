#version 330
#extension GL_ARB_separate_shader_objects : require

// 치킨게임 대왕 병아리: 화면이 달걀 속이 됨 → 금 → 껍질 조각이 떨어지며 드러남 (tools/minigame/make_chick_fx.py)
// A = (껍질 덮임 0~1 (가장자리부터), 금 0~1 (가운데부터), 깨짐 진행 0~1, 씨앗)
// B = (흔들림 px, 비침 (껍질 너머 화면이 보이는 정도), 따뜻한 빛, 비네트)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform EggConfig {
    vec4 A;
    vec4 B;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
vec2 hash2(vec2 p) { return vec2(hash(p), hash(p + 17.3)); }

float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash(i), hash(i + vec2(1, 0)), f.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), f.x), f.y);
}

// 껍질 조각 = 보로노이 칸. 반환: xy = 칸 번호, z = 가장자리까지 거리
vec3 voro(vec2 p) {
    vec2 g = floor(p), f = fract(p);
    float d1 = 9.0, d2 = 9.0; vec2 best = g;
    for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
        vec2 c = g + vec2(x, y);
        vec2 o = vec2(x, y) + 0.15 + 0.7 * hash2(c) - f;
        float d = dot(o, o);
        if (d < d1) { d2 = d1; d1 = d; best = c; } else if (d < d2) d2 = d;
    }
    return vec3(best, sqrt(d2) - sqrt(d1));
}

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 shake = (vec2(hash(vec2(A.w, 1.3)), hash(vec2(A.w, 7.1))) - 0.5) * 2.0 * B.x / OutSize;
    vec2 uv = texCoord + shake;
    vec3 scene = texture(InSampler, clamp(uv, 0.001, 0.999)).rgb;
    vec2 sp = vec2(texCoord.x * aspect, texCoord.y);
    const float CELLS = 4.5;

    // 깨짐: 조각이 통째로 떨어짐. 이 화소 위쪽 칸들 중 "떨어진 만큼 내려와서 여기를 덮는" 조각을 찾음
    vec2 q = sp;
    vec3 cell = voro(q * CELLS);
    float gone = 0.0;
    if (A.z > 0.0) {
        gone = 1.0;
        vec2 g0 = floor(sp * CELLS);
        for (int dy = -1; dy <= 9 && gone > 0.5; dy++) for (int dx = -1; dx <= 1; dx++) {
            vec2 g = g0 + vec2(dx, dy);
            float delay = hash(g + 3.1) * 0.45;
            float t = max(0.0, (A.z - delay) / 0.55);
            float drop = t * t * 1.6;
            vec2 qq = sp + vec2(0.0, drop);
            vec3 c = voro(qq * CELLS);
            if (c.x == g.x && c.y == g.y) { q = qq; cell = c; gone = 0.0; break; }
        }
    }
    vec2 quv = vec2(q.x / aspect, q.y);

    // 덮임: 화면 가장자리부터 울퉁불퉁하게 안쪽으로
    vec2 e2 = min(quv, 1.0 - quv);
    float edge = min(e2.x * aspect, e2.y);
    float wob = (noise(quv * 7.0 + A.w * 0.0) - 0.5) * 0.12;
    float inShell = A.x >= 0.999 ? 1.0 : smoothstep(0.0, 0.02, A.x * 0.62 - edge + wob);
    if (quv.y > 1.0 || gone > 0.5) inShell = 0.0;   // 조각이 빠져나간 자리

    // 껍질 색: 살짝 노르스름한 흰색 + 점 무늬 + 빛이 비치는 얼룩
    float spk = step(0.93, hash(floor(quv * OutSize / 5.0))) * 0.12;
    float blot = noise(quv * 3.0) * 0.12;
    vec3 shell = vec3(0.97, 0.92, 0.82) - spk - blot * vec3(0.2, 0.25, 0.35);
    // 안쪽에서 보는 느낌: 가운데가 밝고 가장자리가 어두움
    float d = length((texCoord - 0.5) * vec2(aspect, 1.0));
    shell *= 1.05 - 0.45 * smoothstep(0.2, 1.0, d);
    shell = mix(shell, scene * vec3(1.1, 0.95, 0.75), B.y);

    // 금: 가운데부터 퍼지는 보로노이 경계 (깨질 땐 조각 사이 틈)
    float crackR = A.y * 1.2;
    float distC = length((quv - 0.5) * vec2(aspect, 1.0));
    float crack = (1.0 - smoothstep(0.0, 0.025, cell.z)) * step(distC, crackR);
    crack *= max(step(0.001, A.y), step(0.001, A.z));
    shell = mix(shell, vec3(0.28, 0.2, 0.12), crack * 0.9);

    vec3 col = mix(scene, shell, inShell);
    // 따뜻한 빛 + 비네트
    col = mix(col, col * vec3(1.15, 1.0, 0.8) + vec3(0.04, 0.03, 0.0), B.z);
    col *= 1.0 - B.w * smoothstep(0.35, 1.1, d);
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

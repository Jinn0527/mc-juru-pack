#version 330
#extension GL_ARB_separate_shader_objects : require

// 달리기 경주 연출 (tools/sports/make_race_fx.py)
// A = (흔들 x, 흔들 y, 확대(1 = 그대로), 번쩍)
// B = (색 반전, RGB 갈라짐, 레인 띠 어긋남, 띠 위상)
// C = (위에서 드리우는 그림자, 사진 판독(세피아+슬릿), 슬릿 위치(<0 끔), 화면 돌기(라디안))
// D = (좌우 바꾸기 0~1, 겹쳐 보임, 물결, 눈꺼풀 0~1)
// E = (색 r, g, b, 물들이기)
// F = (컷인 띠 어둡기, 금빛 선 그어짐 0~1, 띠 기울기, 띠 반높이)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform RaceConfig {
    vec4 A;
    vec4 B;
    vec4 C;
    vec4 D;
    vec4 E;
    vec4 F;
};

layout(location = 0) out vec4 fragColor;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

vec3 tap(vec2 uv) { return texture(InSampler, clamp(uv, 0.001, 0.999)).rgb; }

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 uv = texCoord;

    // ---- 화면 돌기 + 확대 + 흔들기 (가운데 기준)
    vec2 q = (uv - 0.5) * vec2(aspect, 1.0);
    float r = C.w;
    q = mat2(cos(r), -sin(r), sin(r), cos(r)) * q;
    q *= (A.z > 0.0 ? A.z : 1.0);
    uv = 0.5 + q / vec2(aspect, 1.0) + A.xy;

    // ---- 레인 띠: 화면을 세로 8줄로 잘라 줄마다 위아래로 어긋남 (출발 총성)
    if (B.z > 0.0) {
        float col = floor(texCoord.x * 8.0);
        uv.y += B.z * sin(B.w + col * 2.17) * (0.6 + 0.4 * hash(vec2(col, 3.1)));
    }

    // ---- 좌우 바꾸기: 왼쪽 반과 오른쪽 반이 서로 밀려 자리를 바꿈, 이음매는 보라 빛
    float seam = 0.0;
    if (D.x > 0.0) {
        float s = D.x * 0.5;
        float side = texCoord.x < 0.5 ? 1.0 : -1.0;
        uv.x = fract(uv.x + side * s);
        seam = smoothstep(0.012, 0.0, abs(texCoord.x - 0.5)) * sin(D.x * 3.14159);
    }

    // ---- 물결 (술 취함)
    if (D.z > 0.0) {
        uv.x += D.z * 0.012 * sin(texCoord.y * 18.0 + D.z * 40.0);
        uv.y += D.z * 0.008 * sin(texCoord.x * 14.0 + D.z * 27.0);
    }

    // ---- 사진 판독 슬릿: 슬릿 오른쪽은 슬릿 한 줄이 옆으로 늘어진 것처럼 (슬릿 스캔)
    vec2 suv = uv;
    if (C.z >= 0.0 && C.y > 0.0 && texCoord.x > C.z) {
        float drag = (texCoord.x - C.z);
        suv.x = mix(uv.x, C.z + drag * 0.06, C.y);
    }

    // ---- RGB 갈라짐 + 겹쳐 보임
    float sp = B.y;
    vec3 col;
    col.r = tap(suv + vec2(sp, 0.0)).r;
    col.g = tap(suv).g;
    col.b = tap(suv - vec2(sp, 0.0)).b;
    if (D.y > 0.0) {
        vec3 g = tap(suv + vec2(D.y, D.y * 0.3));
        col = mix(col, g, 0.42);
    }

    // ---- 사진 판독: 세피아 + 필름 알갱이 + 빨간 슬릿 선 + 위아래 시간 눈금
    if (C.y > 0.0) {
        float l = dot(col, vec3(0.299, 0.587, 0.114));
        vec3 sep = vec3(l * 1.08 + 0.04, l * 0.92 + 0.02, l * 0.72);
        sep += (hash(floor(texCoord * OutSize / 2.0) + C.y * 13.0) - 0.5) * 0.08;
        col = mix(col, sep, C.y);
        if (C.z >= 0.0) {
            float line = smoothstep(0.0025, 0.0, abs(texCoord.x - C.z));
            col = mix(col, vec3(1.0, 0.15, 0.1), line * C.y);
        }
        float tick = step(0.94, fract(texCoord.x * 40.0)) * (step(texCoord.y, 0.035) + step(0.965, texCoord.y));
        col = mix(col, vec3(0.1, 0.08, 0.05), tick * C.y);
    }

    // ---- 위에서 드리우는 거인 그림자 (가장자리 울퉁불퉁)
    if (C.x > 0.0) {
        float wob = 0.05 * sin(texCoord.x * 9.0 + C.x * 6.0) + 0.03 * sin(texCoord.x * 23.0);
        float edgeY = 1.0 - C.x * 1.15 + wob;
        float sh = smoothstep(edgeY - 0.08, edgeY + 0.08, texCoord.y);
        col *= 1.0 - 0.72 * sh;
    }

    // ---- 색 반전 (번개)
    col = mix(col, 1.0 - col, B.x);

    // ---- 이음매 빛
    col += vec3(0.75, 0.35, 1.0) * seam;

    // ---- 물들이기 + 번쩍
    col = mix(col, col * E.rgb * 1.6, E.w);
    col = mix(col, vec3(1.0), A.w);

    // ---- 컷인: 비스듬한 띠 바깥은 어둡게, 띠 위아래 경계에 금빛 선이 왼쪽/오른쪽에서 그어짐
    if (F.x > 0.0 || F.y > 0.0) {
        vec2 c = (texCoord - 0.5) * vec2(aspect, 1.0);
        float yl = c.y - F.z * c.x;
        float half_ = F.w;
        float outside = smoothstep(half_ - 0.01, half_ + 0.01, abs(yl));
        col *= 1.0 - F.x * outside;
        float xn = texCoord.x;
        float d1 = abs(yl - half_), d2 = abs(yl + half_);
        float g1 = exp(-pow(d1 / 0.0035, 2.0)) + 0.4 * exp(-pow(d1 / 0.025, 2.0));
        float g2 = exp(-pow(d2 / 0.0035, 2.0)) + 0.4 * exp(-pow(d2 / 0.025, 2.0));
        g1 *= smoothstep(F.y + 0.02, F.y - 0.02, xn);           // 위 선은 왼쪽에서
        g2 *= smoothstep(1.0 - F.y - 0.02, 1.0 - F.y + 0.02, xn); // 아래 선은 오른쪽에서
        col += vec3(1.0, 0.82, 0.42) * (g1 + g2) * 1.3;
    }

    // ---- 눈꺼풀: 위아래에서 검은 눈꺼풀이 둥글게 닫힘 (낮잠)
    if (D.w > 0.0) {
        vec2 c = (texCoord - 0.5) * vec2(aspect, 1.0);
        float open = 1.0 - D.w;
        float lid = abs(c.y) - open * 0.55 * sqrt(max(0.0, 1.0 - pow(c.x / (aspect * 0.62), 2.0)));
        col *= 1.0 - smoothstep(-0.015, 0.015, lid);
    }

    fragColor = vec4(col, 1.0);
}

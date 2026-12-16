#ifndef JURU_TITLE_GLSL
#define JURU_TITLE_GLSL

#include <minecraft:globals.glsl>

// 주루마블 칭호 글자 효과 (플러그인 title/Grade.java 와 색을 맞춤)
//   전설 표시색 #FFC201 → 흐르는 무지개
//   영웅 표시색 #B45CFD → 보라 + 하얀 빛줄기
//   신화 "창조주" #E6E6FB → 오색 빛 + 반짝이 + 둥실 떠다님
//   신화 "주몽"   #C81E05 → 진홍→금빛, 화살 빛줄기가 지나가며 글자를 튕김
//   신화 "만계지왕" #F5A30A → 노른자색→금빛, 3초마다 시커멓게 금이 쩍(글자가 제각각 어긋남) → 새하얗게 번쩍하며 튀어 올라 다시 붙음. 밤에도 밝음
//   신화 별빛  #A88CFA → 보라에서 별빛 금색으로 내려오는 세로 그러데이션, 6초마다 별똥별이 부딪힌 듯 번쩍 (모드 TitleFx.star 와 같은 시계)
// 글자 그림자는 원래 색의 1/4 이라 그것도 같이 알아본다.

vec3 juru_hsv(float h, float s, float v) {
    vec3 k = clamp(abs(mod(h * 6.0 + vec3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0);
    return v * mix(vec3(1.0), k, s);
}

bool juru_is(ivec3 c, ivec3 m) {
    ivec3 d = abs(c - m);
    return d.x <= 1 && d.y <= 1 && d.z <= 1;
}

// 0 = 보통, 1 = 전설, 2 = 영웅, 3 = 창조주, 4 = 주몽, 5 = 만계지왕, 6 = 별빛. shadow 는 그림자면 true
int juru_kind(vec3 rgb, out bool shadow) {
    ivec3 c = ivec3(round(rgb * 255.0));
    shadow = false;
    if (juru_is(c, ivec3(255, 194, 1))) return 1;
    if (juru_is(c, ivec3(180, 92, 253))) return 2;
    if (juru_is(c, ivec3(230, 230, 251))) return 3;
    if (juru_is(c, ivec3(200, 30, 5))) return 4;
    if (juru_is(c, ivec3(245, 163, 10))) return 5;
    if (juru_is(c, ivec3(168, 140, 250))) return 6;
    shadow = true;
    if (juru_is(c, ivec3(63, 48, 0))) return 1;
    if (juru_is(c, ivec3(45, 23, 63))) return 2;
    if (juru_is(c, ivec3(57, 57, 62))) return 3;
    if (juru_is(c, ivec3(50, 7, 1))) return 4;
    if (juru_is(c, ivec3(61, 41, 2))) return 5;
    if (juru_is(c, ivec3(42, 35, 62))) return 6;
    shadow = false;
    return 0;
}

const float JURU_CRACK = 0.55;   // 만계지왕: 금 가 있는 시간(초)

float juru_hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

// 주몽 화살: 0..1 위치값 (0.5 = 화살촉). 400px 마다 1.2초에 한 번 지나감
float juru_arrow(float px, float t) { return fract(px / 400.0 - t / 1.2); }

// 표시색이면 효과 색으로 바꿔서 돌려줌. clip = gl_Position
vec4 juru_title_color(vec4 color, vec4 clip) {
    bool shadow;
    int kind = juru_kind(color.rgb, shadow);
    if (kind == 0) return color;
    float px = (clip.x / clip.w * 0.5 + 0.5) * ScreenSize.x;  // 화면 가로 픽셀
    float t = GameTime * 1200.0;                                // 초
    vec3 rgb;
    if (kind == 1) {
        rgb = juru_hsv(fract(px / 240.0 - t * 0.3), 0.62, 1.0);
    } else if (kind == 2) {
        float ph = fract(px / 300.0 - t * 0.45);
        float k = max(0.0, 1.0 - abs(ph - 0.5) * 6.0);
        rgb = mix(vec3(0.706, 0.361, 1.0), vec3(1.0, 0.96, 1.0), k * k);
    } else if (kind == 3) {
        // 창조주: 옅은 오색 빛이 천천히 돌고, 금빛 물결이 지나가고, 가끔 하얗게 반짝
        rgb = juru_hsv(fract(px / 320.0 + t * 0.12), 0.4, 1.0);
        float gold = 0.5 + 0.5 * sin(px / 45.0 - t * 2.2);
        rgb = mix(rgb, vec3(1.0, 0.86, 0.45), gold * gold * 0.55);
        float tw = juru_hash(vec2(floor(px / 7.0), floor(t * 7.0)));
        if (tw > 0.9) rgb = vec3(1.0);
    } else if (kind == 5) {
        // 만계지왕: 진한 노른자 ↔ 금빛이 출렁. 3초마다 0.55초 동안 시커멓게 금 → 새하얗게 번쩍(0.25초 유지) → 금빛으로
        float g = 0.5 + 0.5 * sin(px / 55.0 - t * 2.1 + sin(px / 23.0 + t * 1.3) * 0.6);
        rgb = mix(vec3(1.0, 0.46, 0.0), vec3(1.0, 0.86, 0.22), g);
        float c = mod(t, 3.0);
        float fl = c < JURU_CRACK ? 0.0 : 1.0 - smoothstep(0.25, 0.75, c - JURU_CRACK);
        if (c < JURU_CRACK) rgb = mix(rgb, vec3(0.30, 0.13, 0.03) * (0.7 + 0.6 * juru_hash(vec2(floor(px / 9.0), 4.0))), min(1.0, c / 0.05));
        rgb = mix(rgb, vec3(1.0), fl);
        if (shadow) return vec4(mix(rgb * 0.25, vec3(1.0, 0.62, 0.05), fl), color.a);   // 번쩍일 땐 그림자가 금빛 테두리로
    } else if (kind == 6) {
        // 별빛: 글자 네모의 위쪽 두 점은 보라, 아래쪽 두 점은 별빛 금색 (꼭짓점 순서 왼위·왼아래·오른아래·오른위)
        if (shadow) return vec4(0.063, 0.071, 0.204, color.a);
        int corner = gl_VertexIndex & 3;
        bool top = corner == 0 || corner == 3;
        float sway = 0.5 + 0.5 * sin(px / 70.0 - t * 2.0943951);   // 6초에 두 번
        rgb = top ? mix(vec3(0.47, 0.30, 1.15), vec3(0.72, 0.28, 1.05), sway) : vec3(1.0, 0.90, 0.48);
        float c = mod(t, 6.0) - 0.45;
        float hit = c < 0.0 ? 0.0 : exp(-c * 3.5);
        float tw = step(0.94, juru_hash(vec2(floor(px / 8.0), floor(t * 4.0))));
        rgb = mix(rgb, vec3(1.0, 0.98, 0.88), max(hit * 0.9, tw * 0.8));
    } else {
        // 주몽: 진홍 ↔ 금빛, 화살 빛줄기(앞은 날카롭고 뒤로 꼬리)
        float g = 0.5 + 0.5 * sin(px / 70.0 + t * 1.5);
        rgb = mix(vec3(0.78, 0.07, 0.04), vec3(1.0, 0.75, 0.18), g);
        float a = juru_arrow(px, t);
        float tail = a < 0.5 ? smoothstep(0.30, 0.5, a) : max(0.0, 1.0 - (a - 0.5) * 40.0);
        rgb = mix(rgb, vec3(1.0, 0.97, 0.85), tail);
    }
    if (shadow) rgb *= 0.25;
    return vec4(rgb, color.a);
}

// 글자 위아래 움직임 (클립 좌표 y 에 더할 값). 창조주 = 둥실, 주몽 = 화살 지나갈 때 튕김, 만계지왕 = 금 갈 때 어긋남
float juru_title_dy(vec3 color, vec4 clip) {
    bool shadow;
    int kind = juru_kind(color, shadow);
    if (kind < 3 || kind == 6) return 0.0;
    float px = (clip.x / clip.w * 0.5 + 0.5) * ScreenSize.x;
    float t = GameTime * 1200.0;
    float unit = ScreenSize.y / 540.0;   // 대충 "GUI 한 칸"
    float dy;
    if (kind == 3) {
        dy = sin(t * 2.0 + px / 60.0) * 1.2;
    } else if (kind == 5) {
        // 글자 크기에 맞춘 움직임 (tp = 글자 한 점의 클립 높이: 월드 글자는 원근 + 0.02125 배)
        float tp = abs(ProjMat[1][1]) * (ProjMat[3][3] < 0.5 ? 0.02125 : 1.0);
        float c = mod(t, 3.0);
        if (c < JURU_CRACK) {   // 글자마다 위아래로 어긋나고 부들부들
            float lx = (clip.x - 0.0) * (ScreenSize.x / ScreenSize.y) / tp;   // 글자 점 단위 가로 위치
            return tp * min(1.0, c / 0.05) * (sin(lx * 0.483) * 2.6 + sin(t * 70.0 + lx) * 0.35);
        }
        float s = c - JURU_CRACK;   // 탁 붙으며 튀어 오름
        return tp * 3.2 * sin(s * 13.0) * exp(-s * 5.0);
    } else {
        float a = juru_arrow(px, t);
        dy = a < 0.5 ? smoothstep(0.38, 0.5, a) * 2.5 : max(0.0, 1.0 - (a - 0.5) * 12.0) * 2.5;
    }
    return dy * unit * 2.0 / ScreenSize.y * clip.w;
}

#endif

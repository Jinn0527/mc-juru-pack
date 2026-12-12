#ifndef JURU_TITLE_GLSL
#define JURU_TITLE_GLSL

#include <minecraft:globals.glsl>

// 주루마블 칭호 글자 효과 (플러그인 title/Grade.java 와 색을 맞춤)
//   전설 표시색 #FFC201 → 흐르는 무지개
//   영웅 표시색 #B45CFD → 보라 + 하얀 빛줄기
// 글자 그림자는 원래 색의 1/4 이라 그것도 같이 알아본다.

vec3 juru_hsv(float h, float s, float v) {
    vec3 k = clamp(abs(mod(h * 6.0 + vec3(0.0, 4.0, 2.0), 6.0) - 3.0) - 1.0, 0.0, 1.0);
    return v * mix(vec3(1.0), k, s);
}

bool juru_is(ivec3 c, ivec3 m) {
    ivec3 d = abs(c - m);
    return d.x <= 1 && d.y <= 1 && d.z <= 1;
}

// 0 = 보통, 1 = 전설, 2 = 영웅. shadow 는 그림자면 true
int juru_kind(vec3 rgb, out bool shadow) {
    ivec3 c = ivec3(round(rgb * 255.0));
    shadow = false;
    if (juru_is(c, ivec3(255, 194, 1))) return 1;
    if (juru_is(c, ivec3(180, 92, 253))) return 2;
    shadow = true;
    if (juru_is(c, ivec3(63, 48, 0))) return 1;
    if (juru_is(c, ivec3(45, 23, 63))) return 2;
    shadow = false;
    return 0;
}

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
    } else {
        float ph = fract(px / 300.0 - t * 0.45);
        float k = max(0.0, 1.0 - abs(ph - 0.5) * 6.0);
        rgb = mix(vec3(0.706, 0.361, 1.0), vec3(1.0, 0.96, 1.0), k * k);
    }
    if (shadow) rgb *= 0.25;
    return vec4(rgb, color.a);
}

#endif

#version 330
#extension GL_ARB_separate_shader_objects : require

// 양궁 조준 중 바람: 바람 부는 쪽으로 흘러가는 가는 바람 줄기 (세기 1~3)
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

// Time(0~1 반복), Dir(+1 = 화면 오른쪽으로, -1 = 왼쪽으로), Strength(1~3)
layout(std140) uniform WindConfig {
    float Time;
    float Dir;
    float Strength;
};

layout(location = 0) out vec4 fragColor;

float hash(float n) { return fract(sin(n * 78.233) * 43758.5453); }

void main() {
    vec3 col = texture(InSampler, texCoord).rgb;
    float rows = 70.0;
    float ry = texCoord.y * rows;
    float row = floor(ry);
    float fy = fract(ry);
    float h = hash(row);
    float on = step(1.0 - 0.07 * Strength, h);
    float thick = 1.0 - smoothstep(0.08, 0.3, abs(fy - 0.5));
    float len = 0.12 + 0.16 * hash(row + 5.0);
    float spd = (1.0 + floor(hash(row + 9.0) * 2.0)) * (Strength >= 3.0 ? 2.0 : 1.0);   // 정수 → 끊김 없이 반복
    // 줄기마다 살짝 물결
    float wave = sin(texCoord.x * 9.0 + row) * 0.25 * (1.0 / rows);
    float yy = abs(fract((texCoord.y + wave) * rows) - 0.5);
    thick = 1.0 - smoothstep(0.08, 0.3, yy);
    float x = fract(texCoord.x * 0.9 * Dir - Time * spd + hash(row + 2.0));
    // 앞쪽(바람 가는 쪽)이 진하고 뒤로 갈수록 흐려지는 줄
    float seg = smoothstep(0.0, len, x) * (1.0 - smoothstep(len, len + 0.02, x));
    // 조준점(가운데)은 덜 가리게
    float mask = 0.35 + 0.65 * smoothstep(0.04, 0.22, abs(texCoord.y - 0.5));
    float k = on * thick * seg * mask * (0.045 + 0.03 * Strength);
    col = mix(col, vec3(0.92, 0.97, 1.0), k);
    fragColor = vec4(col, 1.0);
}

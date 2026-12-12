#version 330
#extension GL_ARB_separate_shader_objects : require

// 컬링 패배 연출 전용 (tools/sports/make_curl_fx.py 가 프레임을 만듦)
// A = (확대(1 = 그대로, 작을수록 당김), 색 빠짐, 소용돌이 세기, 소용돌이 반지름)
// B = (아이리스 반지름(크면 끔), 바깥 어둡기, 비네트, 배경 늘어짐(가장자리만 더 당김))
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform EndConfig {
    vec4 A;
    vec4 B;
};

layout(location = 0) out vec4 fragColor;

void main() {
    float aspect = OutSize.x / OutSize.y;
    vec2 q = (texCoord - 0.5) * vec2(aspect, 1.0);
    float d0 = length(q);

    // 확대 + 가장자리만 더 당겨서 배경이 쭉 늘어나 보이게 (버티고)
    float z = A.x * (1.0 - B.w * smoothstep(0.15, 0.9, d0));
    vec2 p = q * z;

    // 소용돌이: 가운데일수록 많이 돎 (배수구로 빨려듦)
    if (A.z != 0.0) {
        float d = length(p);
        float k = max(0.0, 1.0 - d / A.w);
        float a = A.z * k * k;
        float c = cos(a), s = sin(a);
        p = vec2(c * p.x - s * p.y, s * p.x + c * p.y);
        p *= 1.0 - 0.25 * k * k * clamp(A.z / 6.0, 0.0, 1.0);
    }
    vec2 uv = 0.5 + p / vec2(aspect, 1.0);
    vec3 col = texture(InSampler, clamp(uv, 0.001, 0.999)).rgb;

    float l = dot(col, vec3(0.299, 0.587, 0.114));
    col = mix(col, l * vec3(0.72, 0.86, 1.12), clamp(A.y, 0.0, 1.0));
    col *= 1.0 - B.z * smoothstep(0.3, 1.1, d0);

    // 아이리스: 옛날 만화 끝처럼 검은 원이 조여 옴
    float m = smoothstep(B.x, B.x + 0.006, d0);
    col = mix(col, vec3(0.0), m * B.y);
    fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
}

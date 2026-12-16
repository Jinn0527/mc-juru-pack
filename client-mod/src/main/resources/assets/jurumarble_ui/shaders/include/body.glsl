// 스킨을 입은 몸의 상자. 부르는 쪽에서 vec4 skinAt(ivec2) 를 먼저 만들어 둘 것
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
    col = skinAt(ivec2(clamp(uv + q, uv, uv + vec2(2.0 * (px.x + px.z), px.y + px.z) - 0.01)));
    return n;
}

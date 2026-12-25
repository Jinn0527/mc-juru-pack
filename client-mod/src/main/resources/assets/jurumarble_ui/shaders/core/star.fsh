#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// 별 보기: 보던 화면이 밤이 되고, 굽은 호숫가에 다 같이 앉아 하늘을 봄.
// 한 사람에 하나씩 별똥별 → 쏟아짐 → 별자리가 이어지고 빛이 한 사람씩 내려옴. 시각은 Boom = (첫 별, 간격, 쏟아지는 때, 앞에서 몇 명이 별을 받는지)
uniform sampler2D TexA;     // 스킨 0~4
uniform sampler2D TexB;     // 스킨 5~9
uniform sampler2D TexC;     // 호숫가 숲
uniform sampler2D TexD;     // 장면 직전 화면
uniform sampler2D TexI;     // 빈 모래시계 재질과 상자 좌표
uniform sampler2D TexH;     // 투명한 먼 숲
uniform sampler2D TexG;     // 뿌리 주변 관목과 고사리
uniform sampler2D TexF;     // 호수 쪽으로 뻗은 가지
uniform sampler2D TexE;     // 가까운 잎과 잔가지

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

int who = 0;
vec4 skinAt(ivec2 p) { if(who==2 && T.x*13.0/max(Boom.x,0.1)<7.88 && p.y==12 && p.x>=9 && p.x<=14 && p.x!=11 && p.x!=12)return vec4(.18,.10,.08,1.); p.x += (who % 5) * 64; return who < 5 ? texelFetch(TexA, p, 0) : texelFetch(TexB, p, 0); }
#include <jurumarble_ui:body.glsl>

const float SIZE = 1.8 / 32.0, GAP = 1.12, CUT = 1.5;
const vec3 LAMP_C = vec3(1.0, 0.56, 0.22), GOLD = vec3(1.0, 0.80, 0.42);

int N, W;
float t, SHOW, intro;          // SHOW = 쏟아지는 때
vec3 lampAt, flash;     // 등불 자리, 별똥별이 세상을 비추는 빛
vec3 pos[10]; mat3 mat[10];

vec3 aim(float az, float el) { az = radians(az); el = radians(el); return vec3(sin(az) * cos(el), sin(el), -cos(az) * cos(el)); }
vec3 tint(int i) {
    int k = i % 6;
    return k == 0 ? vec3(0.45, 0.75, 1.0) : k == 1 ? vec3(1.0, 0.60, 0.30) : k == 2 ? vec3(0.55, 1.0, 0.70) : k == 3 ? vec3(1.0, 0.48, 0.72) : k == 4 ? vec3(0.76, 0.58, 1.0) : vec3(1.0, 0.86, 0.42);
}
float born(int i) { return Boom.x + float(i) * Boom.y; }
// 35초 서버에서도 기존 수령 시각과 카메라를 유지한다.
bool extended() { return T.y >= 59.5 && Boom.z >= 39.5; }
float gift(int i) { return SHOW + (extended() ? 14.1 + 0.12 * float(i) : 6.0 + 0.16 * float(i)); }       // 빛이 내려오기 시작하는 때 (1.5초 걸림)

// 한 줄기: a 에서 b 로. k = 얼마나 갔나 (1 이 넘으면 사라지는 중)
vec3 streak(vec3 d, vec3 a, vec3 b, float k, float w, vec3 c, float train) {
    if (k <= 0.0 || k > 4.0) return vec3(0);
    vec3 head = normalize(mix(a, b, min(k, 1.0))), tail = normalize(mix(a, b, clamp(k - 0.6, 0.0, 0.98))), v = head - tail, e = d - tail;
    float s = clamp(dot(e, v) / max(dot(v, v), 1e-6), 0.0, 1.0), r = length(d - normalize(tail + v * s)), live = k < 1.0 ? smoothstep(0.0, 0.12, k) : exp(-(k - 1.0) * 9.0);
    float z = w * (0.12 + 0.88 * s), q = length(d - head);
    vec3 sum = (mix(c, vec3(1), 0.75 * s * s * s) * exp(-r * r / (z * z)) * s * s * 2.6 + c * s * s * (0.30 + 1.5 * train) * w * w / (r * r + w * w * 1.6) + mix(c, vec3(1), 0.6) * (exp(-q * q / (w * w * 2.2)) * 2.4 + 0.10 * w / (q + w))) * live;
    if (train > 0.0) {      // 지나간 자리에 남는 빛
        v = head - a; e = d - a; s = clamp(dot(e, v) / max(dot(v, v), 1e-6), 0.0, 1.0); r = length(d - normalize(a + v * s));
        z = w * (1.0 + 2.2 * max(k - s, 0.0));
        sum += c * train * exp(-r * r / (z * z)) * smoothstep(0.0, 0.35, s) * exp(-max(k - s, 0.0) * 1.35) * (0.55 + 0.45 * noise3(d * 46.0));
    }
    return sum;
}

vec3 leadStart() { return aim(-24.0, 17.0); }
vec3 leadEnd() { return aim(18.0, 34.0); }
float leadTime() { return (intro - 10.2) / 2.35; }

const vec2 KNOTS[9] = vec2[9](
    vec2(-0.66,1), vec2(0.66,1), vec2(0.50,0.56), vec2(0,0), vec2(0.50,-0.56),
    vec2(0.66,-1), vec2(-0.66,-1), vec2(-0.50,-0.56), vec2(-0.50,0.56));
const int OUTLINE[11] = int[11](0,1,2,3,4,5,6,7,3,8,0);

vec3 C() { return aim(0.0, extended() ? 53.0 : 62.0); }
// 여덟 외곽점은 각자의 소원. 아홉째는 중심, 열째는 떨어지는 모래알.
vec2 anchor(int i) {
    const int order[9] = int[9](0,5,7,2,6,1,8,4,3);
    return i==9 ? vec2(0,.74) : KNOTS[order[i]];
}
vec3 destination(int i) {
    const vec2 field[10] = vec2[10](vec2(-24,42),vec2(28,23),vec2(-37,28),vec2(12,35),
       vec2(-12,19),vec2(36,41),vec2(-8,34),vec2(6,22),vec2(-24,26),vec2(1,44));
    return aim(field[i].x,field[i].y);
}
vec3 wishLight(vec3 d,int i,float age,vec3 landing) {
    float move = ease(SHOW+5.6+.17*float(i), SHOW+9.05+.12*float(i), t);
    vec3 up=cross(vec3(1,0,0),C());
    vec2 a=anchor(i);
    if (i==9) a.y-=.74*ease(SHOW+11.5,SHOW+12.65,t);
    vec3 dest=normalize(C()+.29*(vec3(a.x,0,0)+up*a.y));
    vec3 point=normalize(mix(landing,dest,move)+up*.14*move*(1.-move));
    vec3 delta=d-point;
    float rr=dot(delta,delta);
    if (rr>.036) return vec3(0);
    vec2 e=abs(vec2(dot(delta,vec3(1,0,0)),dot(delta,up)));
    float pulse=.93+.07*sin(t*2.3+float(i)*1.47)+.7*exp(-pow(abs(age-1.96)/.34,2.));
    vec3 color=mix(tint(i),GOLD,.68*ease(SHOW+9.,SHOW+13.,t));
    float ray=exp(-min(e.x,e.y)*410.-max(e.x,e.y)*52.);
    return ease(1.56,1.86,age)*pulse*(color*(.32*exp(-rr*380.)+1.22*ray)+vec3(2.5)*exp(-rr*11200.));
}
vec3 meteors(vec3 d) {
    vec3 c = streak(d, leadStart(), leadEnd(), leadTime(), 0.0075, vec3(0.68, 0.79, 1.0), 0.42);
    for (int i = 0; i < W; i++) {
        if (extended()) {
            float age=t-born(i);
            if(age<0.) continue;
            vec3 end=destination(i);
            if(age<4.4){
                vec3 start=aim((i%2==0?1.:-1.)*(16.+3.*float(i)),50.+float(i%3)*2.5);
                c+=streak(d,start,end,age/1.82,.0075,tint(i),.62);
            }
            if(age>1.56) c+=wishLight(d,i,age,end);
            continue;
        }
        float k = (t - born(i)) / 0.95; if (k < 0.0 || k > 4.0) continue;
        float h = hash11(float(i) * 3.1 + 1.0), g = hash11(float(i) * 5.7 + 2.0), s = i % 2 == 0 ? 1.0 : -1.0;
        c += streak(d, aim(s * (-30.0 + 14.0 * h), 50.0 + 5.0 * g), aim(s * (14.0 + 24.0 * h), 13.0 + 12.0 * g), k, 0.0085, tint(i), 0.5);
    }
    // 인원이 적은 날에는 별 사이로 작고 먼 유성이 지난다. 소원 별은 실제 인원만 남는다.
    if (extended() && Boom.y>3.5 && t>=Boom.x && t<SHOW-5.) {
        float slot=floor((t-Boom.x)/2.5);
        if(mod(slot*2.5+.01,Boom.y)>2.25 && mod(slot*2.5+.01,Boom.y)<Boom.y-1.5)
            c+=streak(d,aim(-32.+slot*5.,52.),aim(8.+slot*4.,19.),mod(t-Boom.x,2.5)/1.45,.003,vec3(.58,.76,1.),.12);
    }
    if (t > SHOW && t < SHOW + (extended()?10.0:7.5)) {
        vec3 rad = aim(-6.0, 58.0), sx = normalize(cross(rad, vec3(0, 0, -1))), sy = cross(sx, rad);
        int count=extended()?46:24;
        for (int i = 0; i < count; i++) {
            vec3 h = hash33(vec3(float(i) * 1.7, 4.0, 9.0)); float at = SHOW + (extended()?7.35:5.0) * pow(float(i) / float(count), 0.85), dur = 0.75 + 0.45 * h.z, k = (t - at) / dur; if (k < 0.0 || k > 3.0) continue;
            float a = 6.2832 * fract(float(i) * 0.618 + 0.13 * h.x), r0 = 0.08 + 0.32 * h.y, r1 = r0 + 0.65 + 0.45 * h.x;
            vec3 o = sx * cos(a) + sy * sin(a);
            c += streak(d, normalize(rad + o * r0), normalize(rad + o * r1), k, 0.0020 + 0.0040 * h.z * h.z * h.z, mix(tint(i), vec3(0.85, 0.92, 1.0), 0.45), 0.10);
        }
    }
    return c;
}

vec3 figure(vec2 q, float on, float thin, float big) {
    if (dot(q,q) > 4.5 || on <= 0.0) return vec3(0);
    float line = 0.0, star = 0.0;
    for (int i = 0; i < 10; i++) {
        float k, r = segment(q, KNOTS[OUTLINE[i]], KNOTS[OUTLINE[i+1]], k);
        line += exp(-r*r/(thin*thin))*0.55 + 0.0012/(r*r+0.012)*(1.0-smoothstep(1.0,2.1,length(q)));
    }
    for (int i = 0; i < 9; i++) {
        vec2 e = q - KNOTS[i];
        star += big * (exp(-dot(e,e) / (thin * thin * 9.0)) * 2.4 + exp(-abs(e.x) * 14.0 - abs(e.y) / thin * 0.9) * 0.8 + exp(-abs(e.y) * 14.0 - abs(e.x) / thin * 0.9) * 0.8);
    }
    return on * (GOLD * line * 0.85 + vec3(1.0, 0.95, 0.85) * star);
}


vec3 sign_(vec3 d) {        // 하늘의 별자리
    if (extended()) {
        float phase=t-SHOW;
        float z=dot(d,C());
        if (phase<9. || z<.88) return vec3(0);
        vec2 q=vec2(d.x,dot(d,cross(vec3(1,0,0),C())))/(.29*z);
        // 위아래 두 줄기가 중심에서 출발해 소원 별을 한 점씩 잇는다.
        float light=0.;
        for(int i=0;i<10;i++){
            int edge=(i+3)%10;
            float span=clamp((phase-9.45)*1.55-float(i%5),0.,1.);
            if(span<=0.)continue;
            vec2 a=KNOTS[OUTLINE[edge]], b=mix(a,KNOTS[OUTLINE[edge+1]],span);
            float k,r=segment(q,a,b,k);
            light+=span*(.67*exp(-r*r*4300.)+.10*exp(-r*r*165.));
        }
        vec3 dust=vec3(0);
        float drop=ease(12.72,14.1,phase);
        vec2 grain=q+vec2(0,.91*drop);
        dust+=GOLD*ease(12.25,12.72,phase)*(1.-ease(14.,14.45,phase))*
            (3.5*exp(-dot(grain,grain)*980.)+.66*exp(-dot(grain,grain)*75.));
        float glow=ease(10.,12.8,phase);
        for(int i=0;i<9;i++){
            vec2 e=q-KNOTS[i];
            dust+=glow*vec3(1.,.89,.63)*(1.4*exp(-dot(e,e)*730.)+.12*exp(-dot(e,e)*32.));
        }
        return dust+GOLD*light;
    }
    float on = ease(SHOW + 3.4, SHOW + 4.15, t); if (on <= 0.0) return vec3(0);
    vec3 c = C(), x = vec3(1, 0, 0), y = cross(x, c); y *= sign(y.y); float z = dot(d, c); if (z < 0.3) return vec3(0);
    return figure(vec2(dot(d, x), dot(d, y)) / z / 0.235, on, 0.014, 1.0) * (0.9 + 0.1 * sin(t * 2.0));
}

// 오로라: 머리 위 하늘에 떠 있는 커튼. 높이 1~2.6 의 얇은 층을 올려다보며 훑어서 원근이 생김
// (가까운 커튼은 하늘 높이 크게, 먼 쪽은 지평선으로 모임). 아래 끝은 또렷한 초록, 위로 분홍·보라
float curtain(vec2 xz, float k) {       // 커튼 줄에서 얼마나 가까운가 (0~1)
    float o = k * 3.7, z0 = (k == 0.0 ? -1.0 : k == 1.0 ? -2.0 : -3.6) + 0.6 * sin(xz.x * 0.45 + o + t * 0.07) + 0.35 * sin(xz.x * 1.20 - o - t * 0.11) + 0.4 * (noise2(vec2(xz.x * 0.8 + o, t * 0.05)) - 0.5);   // 구불구불 머리 위를 가로지름
    float w = 0.07 + 0.05 * noise2(vec2(xz.x * 0.9 - o, 2.0));
    float dz = xz.y - z0; return exp(-dz * dz / (w * w));
}
vec3 aurora(vec3 d, float a, float fine) {
    if (d.y < 0.03) return vec3(0);
    vec3 sum = vec3(0);
    int steps = fine > 0.5 ? 28 : 12;
    for (int i = 0; i < 28; i++) {
        if (i >= steps) break;
        float h = 1.0 + 2.4 * pow((float(i) + hash21(gl_FragCoord.xy + float(i))) / float(steps), 1.4);   // 아래쪽을 촘촘히
        vec2 xz = d.xz * (h / d.y); float far = length(xz); if (far > 40.0) break;
        float u = h - 1.0;
        for (int k = 0; k < 3; k++) {
            float c = curtain(xz, float(k)); if (c < 0.01) continue;
            float rays = noise2(vec2(xz.x * 26.0 + float(k) * 5.0 + t * 0.5, 1.0 + float(k))) * 0.6 + 0.4 * noise2(vec2(xz.x * 9.0 - t * 0.3, 4.0 + float(k)));
            rays = 0.10 + 0.90 * pow(rays, 3.0) * (0.6 + 0.4 * noise2(vec2(xz.x * 2.2 - t * 0.2, 7.0)));
            float bright = (k == 0 ? 1.0 : k == 1 ? 0.95 : 0.75) * (0.45 + 0.55 * smoothstep(0.2, 0.7, noise2(vec2(xz.x * 0.45 + float(k) * 9.0, t * 0.08))));     // 덩어리져 밝은 곳
            vec3 col = mix(vec3(0.10, 1.0, 0.42), vec3(0.85, 0.25, 0.75), sat(u * 0.9)) * exp(-u * 1.1);
            sum += col * c * rays * bright * smoothstep(40.0, 12.0, far);
        }
    }
    return sum * (2.4 / float(steps)) * 3.2;
}

// 둘레를 한 바퀴 돌면 이어지는 잡음 (뒤쪽에 이음새가 안 생김). f = 1라디안에 몇 개
float anoise(float a, float f, float seed) { return noise2(vec2(cos(a), sin(a)) * f + vec2(seed * 7.3 + 40.0, seed * 3.1 - 20.0)); }

// 뒤쪽 산: 세 겹. 먼 겹일수록 높고 뾰족하며 안개에 묻혀 밝고 푸름. 가까운 겹은 침엽수 숲
float crest(float ang, float f, float seed, int n) {      // 깎인 능선 (봉우리가 뾰족, 골짜기가 둥긂)
    float s = 0.0, a = 0.5, w = 0.0;
    for (int i = 0; i < 5; i++) { if (i >= n) break; float v = 1.0 - abs(2.0 * anoise(ang, f, seed + 3.7 * float(i)) - 1.0); s += a * v * v; w += a; f *= 2.1; a *= 0.48; }
    return s / w;
}
float range(float a, int k) {     // k = 0 먼 산, 1 중간, 2 앞 숲. 높이는 d.y
    if (k == 0) return 0.040 + 0.150 * pow(crest(a, 1.5, 11.0, 5), 1.5) * (0.55 + 0.45 * anoise(a, 0.6, 2.0));
    if (k == 1) return 0.030 + 0.075 * pow(crest(a, 2.6, 2.0, 4), 1.3);
    // 먼 숲: 굵은 굴곡 위에 잔 나뭇잎 결이 겹친 불규칙한 실루엣, 나무 덩어리가 들쭉날쭉
    float h = 0.026 + 0.018 * anoise(a, 4.0, 4.0) + 0.008 * anoise(a, 14.0, 9.0) + 0.0035 * anoise(a, 45.0, 2.0) + 0.0018 * anoise(a, 140.0, 5.0) + 0.0009 * anoise(a, 420.0, 1.0);
    return h + 0.006 * anoise(a, 22.0, 6.0);
}
vec3 mountains(vec3 d, vec3 c, float a) {
    vec3 haze = vec3(0.060, 0.098, 0.190), glow = vec3(0.10, 0.12, 0.22);
    float h0 = range(a, 0), h1 = range(a, 1), h2 = range(a, 2);
    if (d.y < h0) {
        float u = d.y / h0, top = h0 - d.y;
        float rock = fbm3(vec3(cos(a) * 40.0, sin(a) * 40.0, d.y * 120.0), 3);          // 바위 결과 골짜기 그늘
        vec3 m = mix(haze * 0.78, haze * 1.05, u) * (0.82 + 0.30 * rock);
        float snow = smoothstep(0.110, 0.140, h0) * smoothstep(0.040, 0.008, top) * smoothstep(0.42, 0.60, rock + 0.25 * noise3(vec3(cos(a) * 70.0, sin(a) * 70.0, d.y * 300.0)));
        m = mix(m, vec3(0.34, 0.40, 0.55), snow * 0.55);                 // 별빛에 비친 봉우리 눈
        c = mix(m, glow, 0.35 * exp(-d.y * 40.0));                        // 아래쪽은 물안개
    }
    if (d.y < h1) {
        float u = d.y / h1;
        vec3 m = mix(vec3(0.030, 0.052, 0.110), vec3(0.042, 0.070, 0.135), u) * (0.85 + 0.25 * fbm3(vec3(cos(a) * 60.0, sin(a) * 60.0, d.y * 160.0 + 7.0), 3));
        c = mix(m, glow, 0.30 * exp(-d.y * 55.0));
    }
    if (d.y < h2) c = mix(vec3(0.008, 0.013, 0.026), vec3(0.020, 0.032, 0.058), pow(d.y / h2, 3.0)) * (0.85 + 0.3 * noise3(vec3(cos(a) * 260.0, sin(a) * 260.0, d.y * 600.0))) + mix(glow * 0.25, vec3(0), sat(d.y / h2 * 3.0)) + flash * 0.012;
    return c;
}

vec3 sky(vec3 d, float px, float fine) {
    float a = atan(d.x, -d.z), h = max(d.y, 0.0);
    vec3 c = mix(vec3(0.050, 0.085, 0.19), vec3(0.008, 0.013, 0.045), pow(h, 0.42));
    c += vec3(0.10, 0.07, 0.15) * exp(-h * 7.0) * (0.7 + 0.5 * sin(a + 0.8)) + vec3(0.02, 0.10, 0.11) * exp(-h * 13.0);
    vec3 m = normalize(vec3(0.80, 0.42, 0.30)); float b = dot(d, m) + 0.05 * sin(a * 2.0), band = exp(-b * b * 17.0);          // 은하수
    float f = fbm3(d * 3.4 + 2.0, 4), g = fbm3(d * 8.5 + f * 1.6, fine > 0.5 ? 5 : 3), dust = smoothstep(0.36, 0.62, fbm3(d * vec3(6.0, 5.0, 6.0) + 11.0, fine > 0.5 ? 5 : 3)) * exp(-b * b * 60.0);
    c += band * (vec3(0.13, 0.14, 0.26) * pow(f * 1.7, 2.0) + vec3(0.22, 0.12, 0.18) * pow(g * 1.5, 3.0) * exp(-b * b * 40.0)) * (1.0 - 0.80 * dust);
    vec3 s = stars(d, px) * (fine > 0.5 ? 1.25 : 0.35) + starLayer(d.zyx, 210.0, 0.05 + 0.16 * band, px) * 0.42 * (1.0 - 0.7 * dust);
    s *= 0.80 + 0.35 * sin(t * (2.0 + 3.0 * hash31(floor(d * 60.0))) + 40.0 * hash31(floor(d * 60.0) + 3.0));
    c += s * smoothstep(0.02, 0.20, d.y) * (1.0 - 0.35 * ease(SHOW + 3.4, SHOW + 5.0, t));
    c += aurora(d, a, fine) * (1.0 - 0.5 * ease(SHOW, SHOW + 2.0, t));
    c += meteors(d) + sign_(d);
    return mountains(d, c, a);
}

// 호수는 수평선과 좌우로 열려 있다. 앉는 자리와 가까운 물가만 같은 곡선을 따른다.
float bankZ(float x) {
    float r = abs(x);
    float bend = -1.42 * (1.0 - exp(-0.045 * x * x)) + 0.27 * sin(0.92*x) + 0.075 * sin(2.1*x);
    float distant = 0.38 + 1.18 * sin(0.27*x) + 0.39 * sin(0.61*x);
    // 먼 둑은 숲 뒤로 감겨 들어가 수평선까지 직선으로 뻗지 않는다.
    float turn = max(r - 18.0, 0.0);
    return mix(bend, distant, smoothstep(4.5, 12.0, r)) + 0.075*turn*turn;
}

float shore(vec2 p) {
    float rough = 0.12 + 0.48 * smoothstep(4.5, 12.0, abs(p.x));
    return p.y - bankZ(p.x) + (noise2(p * 2.8) - 0.5) * rough;
}


float beat(float a,float b,float c,float d){return ease(a,b,intro)*(1.-ease(c,d,intro));}
float restAmt(){return 1.-ease(8.06,9.31,intro);}
float reach(){return beat(6.58,7.22,7.98,8.46);}
float tap(){return beat(7.06,7.27,7.31,7.51)+beat(7.56,7.77,7.81,8.05);}
float point(){return beat(9.72,10.48,11.65,12.33);}
float lag(int id){return float[8](.32,.06,.65,.41,.23,.52,.13,.71)[id%8];}
float pitchFor(int id,float h){
    float delay=lag(id);
    float p=-.19-.08*h+.018*sin(t*(1.+h)+7.*h);
    p+=.16*beat(9.45+delay,10.34+delay,10.96+delay,12.4+delay);
    if(id==2)p=mix(p+.25*beat(8.7,9.28,9.39,10.25),-1.46+.018*sin(2.4*t)+.052*tap(),restAmt());
    if(id==0)p-=.22*reach();
    if(id==5)p-=.29*beat(1.8,3.45,6.25,8.5);
    if(id==6)p+=.23*beat(2.9,4.25,7.6,9.85);
    return p;
}
vec3 acting(int id,int part,vec3 a,float h,float look){
    float l=lag(id),f=float(id),nap=restAmt();
    float turnTo=beat(2.0+l*2.,2.8+l*2.,4.1+l,5.45+l);
    float see=beat(9.48+l,10.25+l,10.86+l,11.86+l);
    float rise=ease(10.94+l,11.95+l,intro);
    if(part==0){
        a.x=mix(-.025-.16*h,-.34-.16*h,rise)+.24*see+.033*sin(t*1.7+f);
        a.y=.085*sin(.84*t+f*2.)+(.5-h)*.18-look;
        a.z=.042*sin(t*1.25+f*2.1);
        if(id==0){a.y-=.92*beat(5.95,6.76,8.54,9.52);a.x+=.47*reach();}
        if(id==1){a.y+=.46*turnTo-.5*beat(7.55,8.33,8.53,9.6);a.z+=.13*turnTo;}
        if(id==2){
            a=mix(a,vec3(.06+.32*ease(7.68,8.26,intro),.38+.29*ease(7.72,8.4,intro),-.09),nap);
            a.y+=.58*beat(8.46,9.34,9.52,10.28);a.x+=.16*beat(8.9,9.32,9.46,10.);
        }
        if(id==3)a.y-=.68*turnTo;
        if(id==4)a.y+=.68*beat(6.7,7.49,8.7,9.72);
        if(id==5)a.z+=.19*turnTo;
        if(id==6)a.x+=.32*beat(3.1,4.2,6.82,8.5);
        if(id==7)a.y-=.54*beat(4.,5.32,6.55,7.72);
        a.y+=beat(10.1+l,10.6+l,12.1,12.81)*mix(.32,-.26,ease(10.6,12.35,intro));
    }
    if(part==2||part==3){
        if(id==0 && part==2)a=mix(a,vec3(.31,.0,-1.21+.38*tap()),reach());
        if(id==2)a=mix(a,vec3(-.08,0.,part==2?-.21:.17),nap);
        if(id==2 && part==3)a=mix(a,vec3(-2.71,.24,.31),beat(9.09,9.65,9.97,10.61));
        if(id==1 && part==3)a=mix(a,vec3(-1.3,.27,.12),point());
        if(id==5)a=mix(a,vec3(-2.98,0.,part==2?-.27:.27),beat(2.15,3.41,5.9,7.44));
        if(id==6)a.x-=.96*beat(2.85,4.,7.8,9.4);
        if(id==3 && part==2)a=mix(a,vec3(-1.76,0.,-.57),beat(3.33,3.87,4.3,5.15));
    }
    if((part==2||part==3) && id<W){
        float take=ease(.43,1.20,t-gift(id));
        vec3 upDir=mat[id]*normalize(vec3(part==2?-.054:.054,1.,.16));
        a=mix(a,vec3(-3.14159+asin(upDir.z),0.,atan(-upDir.x,upDir.y)),take);
    }
    if(part>=4){
        a.x=-1.43-pitchFor(id,h)+.035*sin(t*1.4+f);
        if(id==7 || id==4)a.x+=.14*sin(t*(2.+h)+f+float(part)*3.);
    }
    return a;
}
void pose() {
    N = int(S.y + 0.5); W = int(Boom.w + 0.5);
    for (int i = 0; i < N; i++) {
        float s = float((i + 1) / 2) * (i % 2 == 1 ? -1.0 : 1.0) + (N % 2 == 0 ? 0.5 : 0.0), h = hash11(float(i) * 7.1 + 3.0);
        float lean = ease(SHOW + 0.8, SHOW + 2.6, t) * (N > 1 ? 1.0 : 0.0), side = s > 0.0 ? 1.0 : s < 0.0 ? -1.0 : 0.0;     // 별이 쏟아진 뒤 옆 사람 쪽으로 기댐
        pos[i] = vec3(s * GAP - side * 0.10 * lean, 0.34, bankZ(s * GAP) + 0.27 + 0.05 * h);

        float bow=(i==0?.26*reach():0.)+(i==3?.11*beat(2.92,3.65,4.3,5.2):0.);
        mat[i]=transpose(turn(vec3(pitchFor(i,h),PI-.069*s+.09*(h-.5),bow+.018*sin(.71*t+h*20.)+side*.14*lean)));
        pos[i]+=transpose(mat[i])*vec3(0,4.*SIZE,0)-vec3(0,4.*SIZE,0);
        if(i==0)pos[i].x+=.085*reach(); if(i==2)pos[i].y+=.026*restAmt();

    }
    flash = vec3(0.55, 0.65, 0.8) * exp(-pow(abs(intro - 11.6) / 0.65, 2.0)) * 0.5;
    for (int i = 0; i < W; i++) flash += tint(i) * exp(-pow((t - born(i) - 0.62) / 0.34, 2.0)) * 1.15;
    flash += vec3(0.72, 0.80, 1.0) * 0.35 * ease(SHOW, SHOW + 1.2, t) * (1.0 - ease(SHOW + 4.6, SHOW + 6.0, t));
    flash += GOLD * 0.55 * ease(SHOW + 4.0, SHOW + 6.0, t);
    lampAt = vec3((N % 2 == 0 ? 0.0 : 0.5) * GAP + 0.05, 0.26, 1.75);
}

// 두 팔을 얼마나 드나 (x = 오른팔, y = 왼팔)
vec2 arms(int i) {
    float h = hash11(float(i) * 4.3 + 8.0), own = i < W ? ease(0.0, 0.35, t - born(i)) * (1.0 - ease(1.2, 1.7, t - born(i))) : 0.0;
    float joy = ease(SHOW + 0.3 + h, SHOW + 0.8 + h, t) * (1.0 - ease(SHOW + 4.2, SHOW + 4.9, t)), take = i < W ? ease(gift(i) + 0.4, gift(i) + 1.2, t) : 0.0;
    vec2 a = h < 0.5 ? vec2(own, 0) : vec2(0, own);
    return max(a, max(vec2(i==3 || i==5, i==5 || i==6 || i==1) * joy, vec2(take)));
}
vec3 palm(int i) { return pos[i] + transpose(mat[i])*vec3(0,.3375,0) + vec3(0, .855 + .008*sin(t*2.+float(i)), .105); }

float person(int id, vec3 ro, vec3 rd, out vec3 alb, out vec3 nor) {
    vec3 o = ro - pos[id]; float b = dot(o, rd), c = dot(o, o) - 1.75;
    if (b * b < c || -b + 1.4 < 0.0) return -1.0;
    who = id; bool slim = skinAt(ivec2(0)).r > 0.5; float arm = slim ? 3.0 : 4.0, best = 1e9, f = float(id), h = hash11(f * 7.1 + 3.0);
    vec3 r0 = mat[id] * o / SIZE, d0 = mat[id] * rd / SIZE; vec2 up = arms(id);
    float s = pos[id].x, wave = ease(SHOW, SHOW + 1.0, t) * (1.0 - ease(SHOW + 4.2, SHOW + 4.9, t)) * 0.22 * sin(t * 7.0 + f * 2.0);

    float look=0.;
    for(int bidx=0;bidx<W;bidx++){
        float k=t-born(bidx)-lag(id)*.33;
        if(k>0. && k<1.53 && (id==bidx || (id+2*bidx)%5<2))
            look+=(bidx%2==0?1.:-1.)*mix(-.27,.33,ease(.0,.91,k))*ease(.0,.32,k)*(1.-ease(.93,1.53,k));
    }
    for (int i = 0; i < 6; i++) {
        vec3 ctr, e, piv, ang; vec2 uv, uv2;
        if (i == 0) { ctr = vec3(0, 12, 0); e = vec3(4); uv = vec2(0); uv2 = vec2(32, 0); piv = vec3(0, 8, 0); ang = vec3(-0.16 - 0.34 * ease(2.8, 6.5, intro) - 0.10 * h, -look + 0.16 * sin(t * 0.5 + f * 2.4), 0.06 * sin(t * 0.6 + f)); }
        else if (i == 1) { ctr = vec3(0, 2, 0); e = vec3(4, 6, 2); uv = vec2(16, 16); uv2 = vec2(16, 32); piv = vec3(0); ang = vec3(0); }
        else if (i == 2) { ctr = vec3(-4.0 - arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(40, 16); uv2 = vec2(40, 32); piv = vec3(-5, 6, 0); ang = mix(vec3(0.46, 0, -0.16), vec3(-2.72 + wave, 0, 0.10), up.x); }
        else if (i == 3) { ctr = vec3(4.0 + arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(32, 48); uv2 = vec2(48, 48); piv = vec3(5, 6, 0); ang = mix(vec3(0.46, 0, 0.16), vec3(-2.72 - wave, 0, -0.10), up.y); }
        else if (i == 4) { ctr = vec3(-2, -10, 0); e = vec3(2, 6, 2); uv = vec2(0, 16); uv2 = vec2(0, 32); piv = vec3(-2, -4, 0); ang = vec3(-1.18 + 0.10 * sin(t * 1.6 + f * 3.0), 0, -0.08); }
        else { ctr = vec3(2, -10, 0); e = vec3(2, 6, 2); uv = vec2(16, 48); uv2 = vec2(0, 48); piv = vec3(2, -4, 0); ang = vec3(-1.18 - 0.10 * sin(t * 1.6 + f * 3.0), 0, 0.08); }
        ang=acting(id,i,ang,h,look); mat3 m = transpose(turn(ang)); vec3 r = m * (r0 - piv) + piv, q = m * d0, n; vec4 k;
        for (int l = 0; l < 2; l++) {
            float z = box(r, q, ctr, e, l == 0 ? 0.0 : i == 0 ? 0.5 : 0.25, l == 0 ? uv : uv2, e * 2.0, k, n);
            if (z >= 0.0 && z < best && (l == 0 || k.a > 0.5)) { best = z; alb = k.rgb; nor = transpose(mat[id]) * (transpose(m) * n); }
        }
    }
    return best > 1e8 ? -1.0 : best;
}

// 물건 상자 하나
float crate(vec3 ro, vec3 rd, vec3 c, vec3 b, out vec3 nor, out vec3 p) {
    vec3 o = ro - c, inv = 1.0 / rd, t0 = (-b * sign(rd) - o) * inv, t1 = (b * sign(rd) - o) * inv; float n = max(max(t0.x, t0.y), t0.z), f = min(min(t1.x, t1.y), t1.z);
    nor = vec3(0); p = vec3(0); if (n > f || n < 0.0) return -1.0;
    nor = -sign(rd) * step(t0.yzx, t0.xyz) * step(t0.zxy, t0.xyz); p = (o + rd * n) / b; return n;
}

vec3 light(vec3 q, vec3 n, vec3 alb, vec3 rd, float dim) {
    vec3 l = lampAt - q; float d2 = dot(l, l), fl = 0.92 + 0.08 * noise2(vec2(t * 5.0, 7.0));
    vec3 c = alb * (vec3(0.040, 0.060, 0.125) * (0.55 + 0.45 * n.y) + vec3(0.06, 0.09, 0.17) * max(-n.z * 0.7 + n.y * 0.5, 0.0));
    c += alb * LAMP_C * fl * dim * 0.80 * max(dot(n, normalize(l)) * 0.8 + 0.2, 0.0) / (0.55 + d2 * 0.75);
    c += alb * flash * (0.04 + 0.15 * max(dot(n, normalize(vec3(0.0, 0.75, -0.55))), 0.0));
    return c + flash * 0.34 * pow(1.0 - max(dot(n, -rd), 0.0), 3.0) * max(n.y * 0.6 - n.z * 0.6, 0.0);
}

const float WATER = -0.42;      // 물높이 (땅은 0)



// 땅에서 자라는 두 겹의 숲. 각 나무의 윤곽 바깥에는 같은 하늘과 산이 보인다.
vec3 treeline(vec3 ro, vec3 rd, vec3 base, float limit) {
    if (rd.z < 0.08) return base;
    for (int i=0; i<2; ++i) {
        float depth = i==0 ? 54.0 : 27.0;
        float k = (depth-ro.z)/rd.z;
        if (k>limit+4.0) continue;
        vec3 p = ro+rd*k;
        float x = p.x/(i==0 ? 64.0 : 47.0);
        float rise = (i==0 ? 0.09 : 0.015) + 0.035*sin(8.3*x+float(i));
        // 숲 양끝은 높이를 낮추며 능선에 접속해 별이 나무를 뚫고 보이지 않게 한다.
        float height = mix(0.18,1.0,1.0-smoothstep(0.50,0.82,abs(x)));
        float v = 0.91 - p.y/((i==0 ? 16.5 : 10.5)*height) + rise;
        float u = i==0 ? 0.43+x*1.3 : 0.5-x;
        float edge = 1.0-smoothstep(0.70,0.86,abs(x));
        if (edge<=0.0 || v<0.0 || v>1.4) continue;
        vec4 tree = textureLod(TexH,vec2(1.0-abs(1.0-mod(u,2.0)),v),0.0);
        vec3 mist = i==0 ? vec3(0.044,0.069,0.137) : vec3(0.008,0.017,0.042);
        vec3 lit = tree.rgb * vec3(0.13,0.125,0.18) + mist;
        lit *= mix(0.62,1.0,smoothstep(0.0,2.4,p.y));
        base = mix(base,lit,smoothstep(0.08,0.82,tree.a) * edge * smoothstep(-4.0,0.0,limit-k));
    }
    return base;
}

// 두 고목만 지면에 고정한다. 잎 사이로 보이는 별과 능선은 sky()에서 한 번만 그린다.
float grove(vec3 rd){
        return 1.-ease(6.70,7.75,intro);
    }
    vec3 woodland(vec3 ro, vec3 rd, vec3 base, float limit) {
        if(grove(rd)<=0.) return base;
        vec3 clearSky=base;
    base = treeline(ro,rd,base,limit);
    // 각 지면의 절반에 해당하는 평면 z + 0.42 * abs(x) = 13.
    float side = (ro.x*rd.z + (13.0-ro.z)*rd.x < 0.0) ? -1.0 : 1.0;
    float denom = rd.z + 0.42*side*rd.x;
    if (denom <= 0.001) return base;
    float k = (13.0-ro.z-0.42*side*ro.x)/denom;
    if (k <= 0.0 || k > limit+1.2) return base;
    vec3 p = ro + rd*k;
    vec2 uv = vec2(0.5-p.x/32.0,0.80-p.y/14.0);
    if (abs(p.x)>16.0 || uv.y < -0.36 || uv.y > 1.0) return base;
    vec4 tree = textureLod(TexC,uv,0.0);
    float edge = min(min(uv.x,1.0-uv.x),uv.y);
    float root = smoothstep(-1.2,0.0,limit-k);
    float alpha = smoothstep(0.05,0.92,tree.a)*smoothstep(0.0,0.045,edge)*root;
    vec3 forest = mix(base,tree.rgb*(0.155+0.21*tree.rgb),alpha);
    // 큰 줄기의 위쪽 갈림길부터 안쪽으로 뻗는 수관. 하늘과 만나는 끝은 잎의 알파로 자른다.
    float reach = (12.0-abs(p.x))/9.5;
    vec2 crown = vec2(reach, (14.3 + 1.35*reach - p.y)/6.65);
    if (reach > 0.0 && reach < 1.0 && crown.y > 0.0 && crown.y < 1.0 && k < limit) {
        crown.y += 0.005*reach*sin(1.1*t+reach*7.0+side);
        vec4 leaves = textureLod(TexF, crown, 0.0);
        float cover = smoothstep(0.09,0.90,leaves.a)*smoothstep(0.0,0.10,reach);
        forest = mix(forest, leaves.rgb*(0.15+0.21*leaves.rgb)*vec3(0.66,0.83,1.0),cover);
    }
    return mix(clearSky,forest,grove(rd));
}

// 숲 끝의 줄기에서 호수 쪽으로 기울어진 가지. 시선이 옆을 지나도 잎 사이로 하늘이 보인다.
vec3 lakeBough(vec3 ro, vec3 rd, vec3 color, float limit, bool upper) {
    const vec2 axis = vec2(-0.6,-0.8), normal = vec2(0.8,-0.6);
    vec2 origin = ro.xz - (upper ? vec2(-11.8,6.9) : vec2(-11.1,8.0));
    float facing = -dot(rd.xz,normal);
    if (facing <= 0.01) return color;
    float k = dot(origin,normal)/facing;
    if (k <= 0.0 || k > limit) return color;
    float along = dot(origin + k*rd.xz,axis);
    float y = ro.y + k*rd.y;
    vec2 uv = upper ? vec2(along/7.0,(11.5+0.56*along-y)/6.5)
                    : vec2(along/11.0,(9.85-y)/7.3);
    if (any(lessThan(uv,vec2(0))) || any(greaterThan(uv,vec2(1)))) return color;
    float breeze = sin(t*0.83 + 6.2*uv.x) + 0.38*sin(t*1.7+uv.y*9.0);
    uv.y += 0.004*uv.x*breeze;
    vec4 leaf = textureLod(TexF,uv,0.0);
    float cover = smoothstep(0.08,0.94,leaf.a) * smoothstep(0.0,0.11,uv.x);
    vec3 lit = leaf.rgb*(0.154+0.24*leaf.rgb)*vec3(0.64,0.85,1.0);
    return mix(color,lit,cover);
}

// 뿌리에서 물가까지 높이가 다른 관목을 잇고 잎 사이로 지면과 하늘을 보인다.
vec3 undergrowth(vec3 ro, vec3 rd, vec3 color, float limit, vec2 start, vec2 span, float height) {
    vec2 normal = vec2(-span.y,span.x);
    float facing = -dot(rd.xz,normal);
    if (facing <= 0.01) return color;
    vec2 origin = ro.xz-start;
    float k = dot(origin,normal)/facing;
    if (k <= 0.0 || k > limit) return color;
    vec2 uv = vec2(dot(origin+k*rd.xz,span)/dot(span,span), 0.92-(ro.y+k*rd.y)/height);
    if (any(lessThan(uv,vec2(0))) || any(greaterThan(uv,vec2(1)))) return color;
    uv.x += 0.0025*sin(t*1.45+uv.x*20.0)*(1.0-uv.y);
    vec4 shrub = textureLod(TexG,uv,0.0);
    float alpha = smoothstep(0.09,0.87,shrub.a) * smoothstep(0.0,0.045,min(uv.x,1.0-uv.x));
    vec3 lit = shrub.rgb*(0.115+0.22*shrub.rgb)*vec3(0.72,0.86,1.0);
    return mix(color,lit,alpha);
}

// 나뭇잎은 먼 숲보다 가까운 위치에 걸어 카메라 이동에 따른 시차를 남긴다.
vec3 branches(vec3 ro, vec3 rd, vec3 color, float limit) {
    if (rd.z > 0.2 && rd.y < 0.14) {
        color = undergrowth(ro,rd,color,limit,vec2(-4.0,19.0),vec2(-16.0,-3.0),3.1);
        color = undergrowth(ro,rd,color,limit,vec2(16.0,16.0),vec2(-22.0,3.0),2.45);
    }
    color = undergrowth(ro,rd,color,limit,vec2(-21.0,7.5),vec2(-8.0,3.0),2.9);
    color = undergrowth(ro,rd,color,limit,vec2(-15.0,5.8),vec2(-9.0,-2.8),3.65);
    color = undergrowth(ro,rd,color,limit,vec2(-8.0,8.3),vec2(-9.5,-7.7),3.6);
    color = undergrowth(ro,rd,color,limit,vec2(-9.2,4.8),vec2(-6.6,-2.6),1.36);
    color = lakeBough(ro,rd,color,limit,true);
    color = lakeBough(ro,rd,color,limit,false);
    if (rd.z <= 0.03 || ro.z > 5.0) return color;
    float k = (5.5 - ro.z) / rd.z;
    if (k > limit) return color;
    vec3 p = ro + k*rd;
    vec2 uv = vec2(0.5 - p.x/26.0, (9.6-p.y)/9.5);
    if (uv.y <= 0.0 || uv.y >= 1.0 || abs(uv.x-0.5) >= 0.5) return color;
    float wind = sin(p.x*0.71 + t*0.83) + 0.42*sin(1.7*t + p.y*1.3 + p.x);
    uv += vec2(0.0035,0.0055)*wind*uv.y;
    vec4 leaf = textureLod(TexE,uv,0.0);
    float opacity = smoothstep(0.0,0.035,uv.y) * (1.0-smoothstep(0.47,0.50,abs(uv.x-0.5)));
    vec3 lit = leaf.rgb * (0.086 + 0.23*leaf.rgb) * vec3(0.65,0.87,1.0);
    return mix(color,lit,leaf.a*opacity);
}

// 2방향으로 엇갈린 풀숲. 밑동은 고정하고 가늘어진 끝만 바람에 기울인다.
vec3 canopy(vec3 ro, vec3 rd, vec3 color,float limit){
        float v=grove(rd);
        if(v<=0.)return color;
        return mix(color,branches(ro,rd,color,limit),v);
    }
    vec3 meadow(vec3 ro, vec3 rd, float limit, vec3 color) {
    if (rd.y >= -0.02 || ro.y + rd.y*limit > 0.32) return color;
    float endRay = min(min(-ro.y/rd.y,limit),21.0);
    if (ro.y + endRay*rd.y > 0.32) return color;
    for (int axis=0; axis<2; axis++) {
        mat2 rot = axis==0 ? mat2(0.8,0.6,-0.6,0.8) : mat2(0.28,-0.96,0.96,0.28);
        vec2 o = rot*ro.xz, d = rot*rd.xz;
        if (abs(d.y)<0.08) continue;
        float row = floor((o.y + d.y*endRay)*8.0 + 0.5*float(axis));
        for (int i=0; i<9; i++, row-=sign(d.y)) {
            float v = (row + 0.5 - 0.5*float(axis))/8.0;
            float along = o.x + d.x*(v-o.y)/d.y;
            v += 0.11*(noise2(vec2(along*6.0,row))-0.5);
            float k = (v-o.y)/d.y;
            float y = ro.y + k*rd.y;
            if (y > 0.32 || k <= 0.0) break;
            if (k > endRay || y < 0.0) continue;
            vec2 p = ro.xz + k*rd.xz;
            if (p.y < bankZ(p.x) + 0.04) continue;
            float cover = 0.68*noise2(p*1.6 + 2.0) + 0.32*noise2(p*6.2);
            float clear = smoothstep(0.36,1.2,length(p-lampAt.xz));
            float height = mix(0.045,0.29,smoothstep(0.27,0.82,cover))*mix(0.26,1.0,clear);
            if (y>height) continue;
            float h = y/height;
            float wind = sin(1.6*t + p.x*1.9 + p.y) * 0.22;
            float x = o.x + d.x*k - y*h*(wind + 1.15*(noise2(p*3.1)-0.5));
            float cell = x*22.0 + hash11(row+27.3)*9.0;
            vec3 seed = hash33(vec3(floor(cell),row,float(axis)+19.0));
            h /= 0.43 + 0.57*seed.x;
            float width = (0.23 + 0.16*seed.z) * (1.0-h*h);
            float dist = abs(fract(cell)-0.5 + (seed.y-0.5)*0.44);
            float aa = min(0.4,k*0.019);
            float alpha = (1.0-smoothstep(width-aa,width+aa,dist)) * (1.0-smoothstep(0.88,1.0,h));
            vec3 blade = mix(vec3(0.012,0.044,0.023),vec3(0.034,0.105,0.11),seed.y);
            blade *= 0.40 + 0.78*h;
            blade += LAMP_C * vec3(0.13,0.18,0.04) * (0.35+h) / (0.75+dot(p-lampAt.xz,p-lampAt.xz));
            color = mix(color,blade,alpha*(1.0-smoothstep(9.0,21.0,k))*0.94);
        }
    }
    return color;
}

// 반딧불이: 풀밭과 물가 위를 느리게 떠다니며 깜빡임
vec3 fireflies(vec3 ro, vec3 rd, float zhit) {
    vec3 s = vec3(0); float on = ease(1.6, 3.0, intro);
    for (int i = 0; i < 26; i++) {
        vec3 h = hash33(vec3(float(i) * 3.3, 1.0, 7.0));
        vec3 p = vec3((h.x - 0.5) * 9.0, 0.12 + 0.95 * h.y, -1.0 + 3.6 * h.z);
        p += vec3(sin(t * 0.37 * (0.6 + h.y) + h.x * 20.0) * 0.35, sin(t * 0.53 + h.z * 15.0) * 0.12, cos(t * 0.29 * (0.7 + h.z) + h.y * 11.0) * 0.3);
        float blink = 0.15 + 0.85 * pow(sat(sin(t * (0.8 + 0.9 * h.x) + h.y * 30.0) * 1.3), 4.0);
        vec3 e = p - ro; float k = dot(e, rd); if (k < 0.0 || k > zhit) continue;
        float d2 = dot(e, e) - k * k, w = 0.010;
        s += (h.z > 0.55 ? vec3(0.45, 0.95, 1.0) : vec3(0.75, 1.0, 0.35)) * blink * on * (exp(-d2 / (w * w)) * 1.4 + 0.00012 / (d2 + 0.0012));
    }
    return s;
}

// 소주병과 잔 (수학으로 깎은 모양). 재료: 1 병 유리, 2 뚜껑, 3 잔
const vec3 BOT1 = vec3(0.38, 0.0, 0.02), BOT2 = vec3(0.62, 0.0, -0.10), CUP1 = vec3(-0.30, 0.0, 0.12), CUP2 = vec3(-0.212, 0.0, -0.10);
float bottle(vec3 p, out float cap) {           // 높이 0~0.40, 바닥 가운데가 원점
    float y = p.y, r = length(p.xz);
    float rad = 0.055 - 0.030 * smoothstep(0.215, 0.325, y) - 0.004 * (1.0 - sat(y / 0.010)) + 0.0015 * smoothstep(0.372, 0.376, y);
    float d = max(max(r - rad, -y), y - 0.405);
    cap = step(0.372, y);
    return d * 0.75;
}
mat3 tipped() { return mat3(0, -1, 0, 1, 0, 0, 0, 0, 1) * mat3(cos(0.5), 0, sin(0.5), 0, 1, 0, -sin(0.5), 0, cos(0.5)); }
float table(vec3 p, out float m, out vec3 lp) {
    float cap, d = 1e9, e; vec3 q;
    q = p - (lampAt * vec3(1, 0, 1) + BOT1); e = bottle(q, cap); if (e < d) { d = e; m = 1.0 + cap; lp = q; }
    q = tipped() * (p - (lampAt * vec3(1, 0, 1) + BOT2 + vec3(0, 0.054, 0))) + vec3(0, 0.20, 0); e = bottle(q, cap); if (e < d) { d = e; m = 1.0 + cap; lp = q + vec3(0, 0, 10); }
    for (int i = 0; i < 2; i++) {
        q = p - (lampAt * vec3(1, 0, 1) + (i == 0 ? CUP1 : CUP2)); float r = length(q.xz);
        e = max(max(r - (0.031 + 0.006 * q.y / 0.075), -q.y), q.y - 0.075); if (e < d) { d = e; m = 3.0; lp = q; }
    }
    return d;
}
vec3 tableNormal(vec3 p) {
    float m; vec3 lp; vec2 k = vec2(0.0008, 0);
    return normalize(vec3(table(p + k.xyy, m, lp) - table(p - k.xyy, m, lp), table(p + k.yxy, m, lp) - table(p - k.yxy, m, lp), table(p + k.yyx, m, lp) - table(p - k.yyx, m, lp)));
}
vec3 glassLook(vec3 p, vec3 n, vec3 rd, float m, vec3 lp) {
    vec3 L = lampAt - p; float dl = length(L); L /= dl;
    float fres = 0.04 + 0.96 * pow(1.0 - max(dot(n, -rd), 0.0), 5.0);
    vec3 rf = reflect(rd, n), env = sky(normalize(vec3(rf.x, abs(rf.y) + 0.05, rf.z)), 0.003, 0.0) * 0.7 + LAMP_C * pow(max(dot(rf, L), 0.0), 90.0) * 6.0 + LAMP_C * pow(max(dot(rf, L), 0.0), 12.0) * 0.4;
    float near = 1.0 / (0.4 + dl * dl * 2.5), back = pow(max(dot(rd, L), 0.0), 3.0), wrap = max(dot(n, L) * 0.6 + 0.4, 0.0);
    if (m > 2.5) {          // 소주잔: 투명, 아래쪽엔 맑은 술
        vec3 tr = vec3(0.30, 0.27, 0.12) * LAMP_C * near * 0.9 + LAMP_C * (0.25 * wrap + 0.9 * back) * near;     // 뒤의 풀밭이 비쳐 보임
        if (lp.y < 0.045) tr += vec3(0.10, 0.12, 0.14) * near + LAMP_C * 0.15 * near;
        return mix(tr, env, fres * 0.9 + 0.08) + LAMP_C * smoothstep(0.072, 0.075, lp.y) * 0.25 * near;
    }
    if (m > 1.5) {          // 초록 쇠뚜껑, 홈이 파임
        float rib = 0.6 + 0.4 * sin(atan(lp.z, lp.x) * 36.0);
        vec3 al = vec3(0.10, 0.32, 0.16) * rib;
        return al * (0.06 + LAMP_C * wrap * near * 1.2) + env * 0.35 * rib;
    }
    bool lying = lp.z > 5.0; if (lying) lp.z -= 10.0;
    vec3 green = vec3(0.05, 0.45, 0.20);
    float full = lying ? 0.0 : step(lp.y, 0.255);                    // 서 있는 병은 술이 어깨까지
    vec3 tr = green * (0.025 + (0.55 * wrap + 1.6 * back) * near * LAMP_C) * (0.55 + 0.45 * full) + green * green * back * near * full * 1.2;
    float ang = atan(lp.z, lp.x), lab = step(0.075, lp.y) * step(lp.y, 0.175) * step(abs(ang - 0.6), 2.4);   // 종이 상표 (뒤쪽은 비침)
    if (lab > 0.5) {
        vec3 paper = vec3(0.86, 0.88, 0.84);
        paper = mix(paper, vec3(0.12, 0.30, 0.62), step(0.150, lp.y) * step(lp.y, 0.163));             // 파란 띠
        paper = mix(paper, vec3(0.12, 0.30, 0.62), step(abs(lp.y - 0.118), 0.016) * step(abs(ang - 0.6), 0.34) * 0.85);   // 가운데 무늬
        paper = mix(paper, vec3(0.75, 0.15, 0.12), step(length(vec2((ang - 0.6) * 0.056, lp.y - 0.092)), 0.006));      // 빨간 점
        return paper * (0.05 + LAMP_C * wrap * near * 1.1) + env * fres * 0.3;
    }
    return mix(tr, env, fres) + env * 0.05 + green * 0.02;
}

// hourglass_0: 한 줄에 상자 하나. 좌표는 아이템 모델 단위의 1/100.
vec3 glassCorner(int offset, int row) {
    vec3 p;
    for (int axis=0; axis<3; ++axis) {
        vec2 bytes = round(texelFetch(TexI, ivec2(offset+axis,row), 0).gb * 255.);
        p[axis] = dot(bytes,vec2(256,1)) * .01;
    }
    return p;
}
vec3 receiveModel(vec3 org,vec3 ray,vec3 center,float id,float age,vec3 bg){
    float theta=.33+.12*sin(id*2.8)+.48*(1.-ease(2.,2.9,age));
    mat3 inv=transpose(turn(vec3(0,theta,0)));
    vec3 o=inv*(org-center)*24.+8.,d=inv*ray;
    float best=1.e6,material=-1.;
    vec3 n=vec3(0),q,h;
    for(int j=0;j<textureSize(TexI,0).y;j++){
        vec3 a = glassCorner(16,j), b = glassCorner(19,j);
        float dist=crate(o,d,(a+b)*.5,(b-a)*.5,h,q);
        if(dist>0. && dist<best){best=dist;n=h;material=round(texelFetch(TexI,ivec2(22,j),0).b*255.);}
    }
    if(material<0.)return bg;
    vec3 pt=o+d*best;
    vec2 uv=abs(n.y)>.5?pt.xz:vec2(abs(n.z)>.5?pt.x:pt.z,16.-pt.y);
    vec3 al=texelFetch(TexI,ivec2(clamp(uv,0.,15.99))+ivec2(0,int(material)*16),0).rgb;
    float key=.46+.35*n.z+.25*n.y-.17*n.x;
    vec3 lit=pow(al,vec3(1.8))*(key+.3);
    float trim=exp(-pow(abs(abs(pt.y-8.)-6.91)*8.,2.));
    if(material<.5)lit+=vec3(.12,.075,.24)+GOLD*trim*.64;
    if(material==1.)lit+=GOLD*(.23+.73*exp(-pow(abs(pt.y-8.-4.*sin(age*3.+id))*.89,2.)));
    if(material==2.)lit+=vec3(.2,.45,.7);
    return lit;
}

vec3 scene(vec2 c) {
    pose();
    // 서버의 첫 개인 소원까지를 13초로 정규화해 구버전에서도 자막과 겹치지 않는다.
    float orbit = ease(4.42, 7.85, intro), angle = PI * orbit;
    float lift = ease(11.0, 12.95, intro), settle = extended() ? ease(12.1, 14.15, intro) : ease(13.15, 15.45, intro);
    float fin = ease(SHOW + 2.6, SHOW + 6.2, t);
    float spread = float(N) * GAP * 0.5;
    float front = max(4.0, 1.3 + spread * 1.06);
    float back = min(5.55, max(3.5, 1.0 + spread));
    float lake = ease(6.0, 9.25, intro) * (1.0 - settle);
    float sweep = ease(5.6, 7.95, intro) * (1.0 - ease(7.95, 11.2, intro));
    vec3 ro = vec3((spread + 3.0) * sin(angle) + 2.1 * sweep + 0.1 * sin(t * 0.17),
                   mix(1.53, 1.02, orbit) + lake * (1.55 + back * 0.27) + 0.02 * sin(t * 0.6) * (1.0 - lake),
                   0.42 - cos(angle) * mix(front, back, orbit) - 0.35 * fin);
    // 호수에 비친 유성부터 보여 준 다음 같은 유성이 보이도록 시선을 들어 올린다.
    float pitch = mix(-3.0, -16.0, ease(5.3, 9.0, intro)) - 5.5 * ease(9.0, 10.2, intro);
    pitch = mix(pitch, 19.0 + 1.5 * fin + 24.0 * ease(SHOW+1.88,SHOW+3.76,t)*(1.-ease(SHOW+6.12,SHOW+7.98,t)) - 11.9*ease(SHOW+6.44,SHOW+8.15,t), lift);
    float yaw = degrees(atan(-ro.x, ro.z - 0.42)) + 9.0 * sweep;
    vec3 lead = mix(leadStart(), leadEnd(), sat(leadTime()));
    yaw += degrees(atan(lead.x, -lead.z)) * 0.66 * ease(9.0, 10.32, intro) * (1.0 - lift);
    vec3 f = aim(yaw, pitch); f=normalize(mix(f,normalize(vec3(1.08,.60,.82)-ro),.87*beat(5.74,7.2,8.33,9.91)));
    float rise = ease(SHOW+10.12, SHOW+12.75,t);
    if (extended()) {
        // 모래알이 내려오면 선물을 따라 내려와 별자리와 뒷모습을 한 화면에 담는다.
        float phase=t-SHOW;
        float skyward=ease(.15,8.7,phase);
        float follow=ease(14.05,16.05,phase);
        float drift=ease(Boom.x+2.,SHOW-5.,t);
        float still=ease(-5.,0.,phase);
        pitch=mix(pitch, 19.+4.*drift-3.*still+32.*skyward-41.*follow+17.5*ease(16.25,18.95,phase),lift);
        yaw+=3.5*sin(6.2831853*drift);
        ro.z+=.85*still+1.05*ease(16.25,19.,phase);
        ro.y+=.22*still+.34*ease(16.7,20.,phase);
        if(lift>0.) f=aim(yaw,pitch);
        rise=0.;
    }
    ro += vec3(0, 2.2, 0.6) * rise * rise; f = normalize(mix(f, C(), rise));
    vec3 r = normalize(cross(f, vec3(0.010 * (1.-rise) * sin(t * 0.3), 1, 0))), u = cross(r, f);
    float zoom = (1.30 + .85*beat(5.7,7.23,8.3,9.83)) * (1.0 + 1.15 * ease(8.75,10.42,intro) * (pow(1.0-ease(10.83,12.65,intro),2.0)));
    if (extended()) zoom-=.41*ease(SHOW+16.25,SHOW+18.95,t);
    float px = 1.0 / (zoom * 450.0); vec3 rd = normalize(f * zoom + r * c.x * T.z + u * c.y);


    float z = 1e9; vec3 alb = vec3(0), n = vec3(0), col = vec3(0), a, b, q; bool hit = false; float dim = 1.0;
    if (rd.y < 0.0) {
        float k = -ro.y / rd.y; q = ro + rd * k;
        float land = shore(q.xz);

        if (land >= 0.0) {         // 호숫가 땅
            z = k; hit = true; n = vec3(0, 1, 0);
            // 호숫가 풀밭: 풀잎 결, 이끼 낀 곳과 흙이 드러난 곳, 들꽃, 물가 쪽은 젖은 돌
            float patch_ = fbm3(vec3(q.xz * 0.9, 1.0), 3);
            float blade = noise2(q.xz*23.0), fine2 = noise2(q.xz*82.0);
            alb = mix(vec3(0.12,0.18,0.11),vec3(0.19,0.37,0.23),patch_) * (0.62+0.36*blade+0.22*fine2);
            n = normalize(vec3((blade - 0.5) * 0.35, 1.0, (fine2 - 0.5) * 0.25));
            // 달빛을 받는 물가의 이끼와 젖은 자갈
            float moss = (1.0 - smoothstep(0.1, 2.4, land)) * smoothstep(0.24, 0.70, patch_);
            alb += vec3(0.02, 0.19, 0.18) * moss * (0.45 + blade);
            float lip = 0.10 + 0.08 * noise2(vec2(q.x * 3.0, 1.0));
            if (land < lip) { float st = noise2(q.xz * vec2(9.0, 30.0)); alb = mix(vec3(0.20, 0.20, 0.22), vec3(0.32, 0.31, 0.30), st) * (0.7 + 0.4 * fine2); n = normalize(vec3((st - 0.5) * 0.8, 1.0, 0.3)); }   // 물가의 젖은 돌
            for (int i = 0; i < N; i++) { vec2 w = (q.xz - pos[i].xz) * vec2(1.0, 1.15); dim *= 1.0 - 0.62 * exp(-dot(w, w) * 7.0); }
        } else {                                     // 물: 하늘이 거울처럼 비침
            float w = (WATER - ro.y) / rd.y; z = w; q = ro + rd * w; float fade = 1.0 / (1.0 + w * 0.05);
            vec2 wv = vec2(noise2(q.xz * vec2(1.1, 2.6) + t * 0.35) - 0.5, noise2(q.xz * vec2(1.4, 3.1) - t * 0.28 + 9.0) - 0.5) * 0.055 * fade + (vec2(noise2(q.xz * 0.35 + t * 0.12), noise2(q.xz * 0.35 + 4.0 - t * 0.1)) - 0.5) * 0.03;
            // 물가에서 간헐적으로 번지는 작은 파문
            vec2 delta = q.xz - vec2(-2.1, -5.5);
            float radius = length(delta), age = mod(t + 0.6, 4.5);
            float ring = radius - age * 0.72;
            wv += delta / max(radius, 0.01) * (0.035 * sin(30.0 * ring) * exp(-ring * ring * 13.0)
                  * smoothstep(0.0, 0.4, age) * (1.0 - smoothstep(1.0, 3.4, age)));
            vec3 m = normalize(vec3(rd.x + wv.x, abs(rd.y) + 0.004 + abs(wv.y) * 0.4, rd.z));
            float steep = sat(-rd.y * 2.2 - 0.25);                         // 가까이 내려다보는 물은 어둡고 흐릿하게
            col = sky(m, px * (1.35 + 0.85 * steep), 0.0) * mix(0.61, 0.19, sat(-rd.y * 2.0)) + vec3(0.002, 0.006, 0.014);
            col = mix(col, vec3(0.010, 0.018, 0.035) + col * 0.08, steep * 0.85);
            // 잔물결에는 별의 중심광을 남기고 긴 보랏빛 반사광만 흩뜨린다.
            if (intro > 10.2 && intro < 13.0 && m.z < 0.0) {
                float k = leadTime();
                vec3 head = normalize(lead);
                vec2 offset = (m.xy - head.xy) * vec2(38.0, 8.0);
                col += vec3(0.24, 0.20, 0.55) * exp(-dot(offset, offset)) * smoothstep(0.0, 0.12, k)
                     * (1.0 - smoothstep(0.93, 1.18, k)) * noise2(q.xz * vec2(2.0, 36.0));
            }
            vec3 mirror = vec3(ro.x, 2.0*WATER-ro.y, ro.z);
            col = canopy(mirror, m, woodland(mirror, m, col * 2.5, 1e6), 1e6) / 2.5;
            float ripple = noise2(q.xz * vec2(5.0, 16.0) + vec2(t*0.16, t*0.8));
            col += vec3(0.012,0.024,0.044) * smoothstep(0.56,0.93,ripple) * fade * smoothstep(0.0,0.6,-rd.z);
            col += vec3(0.045, 0.075, 0.13) * exp(-abs(rd.y) * 42.0);
            col += vec3(0.045, 0.08, 0.14) * exp(-ring * ring * 16.0) * pow(abs(sin(ring * 20.0)), 2.0)
                 * smoothstep(0.0, 0.4, age) * (1.0 - smoothstep(1.0, 3.4, age));
            // 수면까지의 경사면에서 광선과 만나는 지점을 찾는다.
            float beach = shore(q.xz);
            if (beach > -0.68) {
                float lo = k, hi = w;
                for (int i = 0; i < 6; ++i) {
                    float mid = 0.5 * (lo+hi);
                    vec3 p = ro + rd * mid;
                    if (shore(p.xz) > 0.68 * p.y / (-WATER)) hi = mid;
                    else lo = mid;
                }
                z = hi;
                q = ro + rd*z;
                float stone = fbm3(q*vec3(4.0,7.0,4.0),3);
                float moss = smoothstep(-0.32,-0.03,q.y+0.17*(stone-0.5));
                col = mix(vec3(0.035,0.046,0.073),vec3(0.015,0.063,0.050),moss)
                    * (0.28+stone) * (0.62+0.6*noise2(q.xz*35.0));
            } else {
                col += vec3(0.05,0.115,0.165) * exp((beach+0.68)*3.6) * noise2(q.xz*12.0);
            }
        }
    } else col = sky(rd, px, 1.0) + vec3(0.045, 0.075, 0.13) * exp(-abs(rd.y) * 42.0) * (1.0-smoothstep(0.0,0.48,rd.z));

    bool shade = hit; float glow = 0.0; int hid = -1;
    for (int i = 0; i < N; i++) { float k = person(i, ro, rd, a, b); if (k > 0.0 && k < z) { z = k; alb = pow(a, vec3(1.7)) + 0.012; n = b; shade = true; dim = 1.0; hid = i; } }
    { // 등불과 술병

        float k=crate(ro,rd,lampAt+vec3(0,.066,0),vec3(.186,.323,.186),b,q);
        if(k>0. && k<z){
            for(int j=0;j<9;j++){
                vec3 center=vec3(0), halfsize=vec3(.159,.163,.159);
                if(j==1){center.y=-.204;halfsize=vec3(.184,.044,.184);}
                if(j==2){center.y=.195;halfsize=vec3(.184,.036,.184);}
                if(j==3){center.y=.251;halfsize=vec3(.115,.023,.115);}
                if(j==4){center.y=.368;halfsize=vec3(.088,.018,.023);}
                if(j==5||j==6){center=vec3(j==5?.07:-.07,.314,0);halfsize=vec3(.018,.045,.023);}
                if(j==7||j==8){center.y=j==7?-.15:.15;halfsize=vec3(.169,.013,.169);}
                k=crate(ro,rd,lampAt+center,halfsize,b,q);
                if(k<=0. || k>=z)continue;
                z=k;shade=false;
                float x=b.x!=0.?q.z:q.x;
                float u=floor((x+1.)*5.)-4.5,v=floor((q.y+1.)*5.)-4.5;
                float pat=hash21(vec2(u,v)+float(j)*11.);
                col=vec3(.019,.026,.054)*(.72+.7*pat+.85*max(0.,b.y));
                if(j==0 && abs(u)<4. && !(abs(u)>3. && abs(v)>3.)){
                    float hot=clamp(1.24-length(vec2(u,v+.7))*.23+.22*pat,0.,1.);
                    col=mix(vec3(1.,.125,.009),vec3(2.,1.22,.36),hot*hot)*(.92+.08*noise2(vec2(t*5.,7.)));
                }else if(j==7||j==8)col=vec3(.38,.125,.028)*(.78+.35*pat);
                else if(j==1||j==2)col+=vec3(.045,.026,.015)*step(.48,abs(q.y));
            }
        }
    }
    if (shade) {
        q = ro + rd * z; col = light(q, n, alb, rd, dim);
    }
    if (hid < 0 && z > 6.0) {
        float haze = smoothstep(15.0, 65.0, z);
        if (hit) col = mix(col, vec3(0.021,0.041,0.076), haze*0.75);
        col = woodland(ro, rd, col, z);
    }
    if (hid >= 0 && hid < W) {                                      // 내 소원 별이 지나갈 때 그 별 색으로 빛남
        float g = exp(-pow((t - born(hid) - 0.9) / 0.7, 2.0)) + 0.25 * ease(gift(hid) + 0.4, gift(hid) + 1.4, t);
        col += tint(hid) * g * (0.10 + 0.35 * pow(1.0 - max(dot(n, -rd), 0.0), 2.0));
    }
    if (hit && hid < 0) for (int i = 0; i < W; i++) {               // 그 빛이 풀밭에도 번짐
        vec2 w = q.xz - pos[i].xz; col += tint(i) * exp(-pow((t - born(i) - 0.9) / 0.7, 2.0)) * 0.10 * exp(-dot(w, w) * 4.0);
    }
    {   // 소주병과 잔
        vec3 cc = lampAt * vec3(1, 0, 1) + vec3(0.15, 0.2, 0.0), oc = ro - cc; float bb = dot(oc, rd), c2 = dot(oc, oc) - 0.55 * 0.55, hd = bb * bb - c2;
        if (hd > 0.0) {
            float k = max(-bb - sqrt(hd), 0.0), kend = min(-bb + sqrt(hd), z), m; vec3 lp;
            for (int i = 0; i < 80; i++) {
                if (k > kend) break;
                float d = table(ro + rd * k, m, lp);
                if (d < 0.0004) { vec3 p = ro + rd * k; vec3 nn = tableNormal(p); table(p, m, lp); col = glassLook(p, nn, rd, m, lp); z = k; break; }
                k += max(d, 0.0006);
            }
        }
    }
    { vec3 l = lampAt - ro; float k = dot(l, rd); if (k < z + 0.3) { float r2 = dot(l, l) - k * k; col += LAMP_C * 0.010 / (r2 + 0.075); } }
    col = meadow(ro,rd,z,col);
    col = canopy(ro,rd,col,z);
    col += fireflies(ro, rd, z);

    // 별자리에서 한 사람씩 내려오는 빛, 머리 위에 받아 든 것
    for (int i = 0; i < W; i++) {
        float g = t - gift(i); if (g < 0.0) continue;
        vec3 to = palm(i), from = ro + C() * 30.0; float k = ease(0.0, 1.5, g), s; k *= k * 0.4 + 0.6;
        vec3 p1 = mix(from, to, k), p0 = mix(from, to, max(0.0, k - 0.30 * (1.0 - ease(1.3, 2.1, g))));
        vec3 e1 = p1 - ro, e0 = p0 - ro; vec2 h1 = vec2(dot(e1, r), dot(e1, u)) / dot(e1, f) * zoom, h0 = vec2(dot(e0, r), dot(e0, u)) / dot(e0, f) * zoom, me = c * vec2(T.z, 1);
        float d = segment(me, h0, h1, s), w = 0.006; float live = 1.0 - ease(1.5, 2.2, g);
        col += GOLD * live * (exp(-d * d / (w * w)) * s * s * 1.6 + s * s * 0.0035 / (d + 0.008));
        vec2 m = me - h1; float gl = length(m), on = ease(1.2, 1.8, g);
        col += GOLD * (exp(-gl * gl / 0.00035) * 1.6 * (1.0 - on) + 0.0030*(1.-ease(1.86,2.2,g)) / (gl + 0.05));
        col += figure(m / (0.25 * zoom / dot(e1, f)), on, 0.065, 0.12) * 1.5 * on * (1.-ease(1.94,2.09,g));
        float bloom=exp(-pow(abs(g-2.06)/.162,2.));
        float solid=ease(1.98,2.16,g);
        float distToSpot=length(cross(to-ro,rd));
        if(dot(to-ro,rd)>0. && distToSpot<.80){
            float radius=distToSpot;
            col+=vec3(1.,.50,.11)*.12*exp(-10.*radius*radius)*solid;
            if(solid>0. && radius<.405)
                col=mix(col,receiveModel(ro,rd,to,float(i),g,col),solid);
            col+=vec3(1.,.78,.41)*bloom*(3.1*exp(-19.*radius*radius)+.28*exp(-5.*radius*radius));
            vec2 xy=vec2(dot(rd,r)-dot(normalize(to-ro),r),dot(rd,u)-dot(normalize(to-ro),u))*length(to-ro);
            col+=GOLD*bloom*1.25*exp(-min(abs(xy.x),abs(xy.y))*92.-radius*3.);
        }

        col += GOLD * 0.25 * exp(-pow((g - 1.4) / 0.16, 2.0)) * 0.03 / (gl * gl + 0.03);
    }
    return col;
}

void main() {
    t = T.x; intro = t * 13.0 / max(Boom.x, 0.1); SHOW = Boom.z; vec2 c = texCoord * 2.0 - 1.0; vec3 col;
    float into = ease(0.55, 0.0, CUT + 0.75 - intro);       // 보던 화면 → 밤
    vec3 old = vec3(0);
    if (into < 1.0) {   // 위에서부터 어두워지고 그 자리에 별이 돋음
        float down = sat(t * 1.15 - (1.0 - texCoord.y) * 0.75);
        old = pow(texture(TexD, texCoord).rgb, vec3(1.8)); float g = dot(old, vec3(0.3, 0.55, 0.15));
        old = mix(old, mix(vec3(g), old, 0.25) * vec3(0.16, 0.26, 0.55) * 0.55, down) * (1.0 - 0.75 * sat(t - 0.8));
        N = W = 0; flash = vec3(0);
        old += stars(normalize(vec3(c.x * T.z, c.y + 1.1, -1.4)), 0.0015) * down * smoothstep(0.25, 0.9, texCoord.y) * sat(t * 1.4 - 0.4);
    }
    col = into > 0.0 ? scene(c) : vec3(0);
    col = grade(col * 1.5 * (1.0 - 0.26 * dot(c, c) * 0.5));
    col = mix(pow(old, vec3(1.0 / 1.8)), col, into);
    fragColor = vec4(col + (hash21(gl_FragCoord.xy + 3.0) - 0.5) / 255.0, 1.0);
}

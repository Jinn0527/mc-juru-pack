#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// Starpath: Boom = first gate, interval, braking time, viewer plus visible riders.
uniform sampler2D TexC;
uniform sampler2D TexA;     // 스킨 0~4
uniform sampler2D TexB;     // 스킨 5~9
uniform sampler2D TexD;     // 장면 직전 화면

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

int who = 0;
vec4 skinAt(ivec2 p) { p.x += (who % 5) * 64; return who < 5 ? texelFetch(TexA, p, 0) : texelFetch(TexB, p, 0); }
#include <jurumarble_ui:body.glsl>

const float SIZE = 1.8 / 32.0, START = 0.0, GATES = 13.0;
const vec3 GOLD = vec3(1.0, 0.80, 0.42), SAND = vec3(0.86, 0.70, 0.45);

float t;
int N;

// ───────────── 길 ─────────────
float X(float z) { return 7.0 * sin(z * 0.035) + 2.6 * sin(z * 0.09 + 1.3); }
float Y(float z) { return 5.0 * sin(z * 0.05 + 0.5) + 2.2 * sin(z * 0.12) + 3.0 * sin(z * 0.021 + 2.0); }
vec3 P(float z) { return vec3(X(z), Y(z), z); }

float ARRIVE() { return Boom.z; }
// 달린 거리: 출발 → 점점 빨라짐 → 도착하며 천천히 멈춤
float D(float x) {
    float u = max(x - START, 0.0), a = ARRIVE() - START;
    if (u < a) return 9.0 * u + 0.18 * u * u;
    float v = 9.0 + 0.36 * a, k = 2.6, w = min(u - a,1.65);
    return 9.0 * a + 0.18 * a * a + v * (1.0 - exp(-k * w)) / k;
}
float gateT(int i) { return Boom.x + float(i) * Boom.y; }

vec3 hue(int i) {   // 겨울 → 봄 → 여름 → 가을 → 겨울
    float m = float(i);
    return i >= 12 ? GOLD * 1.4 : m < 2.0 ? vec3(0.55, 0.75, 1.0) : m < 5.0 ? vec3(1.0, 0.62, 0.80) : m < 8.0 ? vec3(0.55, 1.0, 0.62) : m < 11.0 ? vec3(1.0, 0.62, 0.30) : vec3(0.85, 0.92, 1.0);
}

float camZ;
// ───────────── 앞자리 사람들 (카메라 기준) ─────────────
vec3 pos[9]; mat3 mat[9];
vec3 seat[9];
float stand, stepOut;
void pose() {
    N = min(int(Boom.w + .5),9);
    stand=ease(18.12,18.72,t);
    stepOut=ease(18.58,19.72,t);
    float drop=sat((Y(camZ)-Y(camZ-6.))*.25);
    for(int i=0;i<N;i++){
        float d=2.35+1.85*float(i);
        vec2 bend=P(camZ-d).xy-P(camZ).xy-(P(camZ-2.35).xy-P(camZ).xy)*d/2.35;
        seat[i]=vec3(.80*bend.x-1.23*stepOut,-1.84+.80*bend.y-.38*stand,-d+.46*stepOut);
        pos[i]=seat[i]+vec3(1.64*stepOut,.54*stand+.34*sin(PI*stepOut)-.2*stepOut,-.73*stepOut);
        mat[i]=transpose(turn(vec3(-.08*drop,.0+PI-.72*sin(PI*stepOut),.025*sin(t*1.7+float(i)))));
    }
}
float person(int id, vec3 ro, vec3 rd, out vec3 alb, out vec3 nor) {
    vec3 o = ro - pos[id]; float b = dot(o, rd), c = dot(o, o) - 1.75;
    if (b * b < c || -b + 1.4 < 0.0) return -1.0;
    who = id; bool slim = skinAt(ivec2(0)).r > 0.5; float arm = slim ? 3.0 : 4.0, best = 1e9, f = float(id), h = hash11(f * 7.1 + 3.0);
    vec3 r0 = mat[id] * o / SIZE, d0 = mat[id] * rd / SIZE;
    float up = sat((P(camZ - 6.0).y - P(camZ).y) * -0.3 + (h > 0.5 ? 0.2 : 0.0)) * (1.-stand), wave = 0.25 * sin(t * 8.0 + f * 2.0);
    float stride=.47*sin(2.*PI*stepOut);
    for (int i = 0; i < 6; i++) {
        vec3 ctr, e, piv, ang; vec2 uv, uv2;
        if (i == 0) { ctr = vec3(0, 12, 0); e = vec3(4); uv = vec2(0); uv2 = vec2(32, 0); piv = vec3(0, 8, 0); ang = vec3(-0.1 + 0.08 * sin(t * 0.9 + f), 0.25 * sin(t * 0.5 + f * 2.4), 0.0); }
        else if (i == 1) { ctr = vec3(0, 2, 0); e = vec3(4, 6, 2); uv = vec2(16, 16); uv2 = vec2(16, 32); piv = vec3(0); ang = vec3(0); }
        else if (i == 2) { ctr = vec3(-4.0 - arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(40, 16); uv2 = vec2(40, 32); piv = vec3(-5, 6, 0); ang = mix(vec3(-.6*(1.-stand)-stride, 0, -0.1), vec3(-2.8 + wave, 0, 0.15), sat(up)); }
        else if (i == 3) { ctr = vec3(4.0 + arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(32, 48); uv2 = vec2(48, 48); piv = vec3(5, 6, 0); ang = mix(vec3(-.6*(1.-stand)+stride, 0, 0.1), vec3(-2.8 - wave, 0, -0.15), sat(up)); }
        else if (i == 4) { ctr = vec3(-2, -10, 0); e = vec3(2, 6, 2); uv = vec2(0, 16); uv2 = vec2(0, 32); piv = vec3(-2, -4, 0); ang = vec3(-1.45*(1.-stand)+stride, 0, -0.05); }
        else { ctr = vec3(2, -10, 0); e = vec3(2, 6, 2); uv = vec2(16, 48); uv2 = vec2(0, 48); piv = vec3(2, -4, 0); ang = vec3(-1.45*(1.-stand)-stride, 0, 0.05); }
        mat3 m = transpose(turn(ang)); vec3 r = m * (r0 - piv) + piv, q = m * d0, n; vec4 k;
        for (int l = 0; l < 2; l++) {
            float z = box(r, q, ctr, e, l == 0 ? 0.0 : i == 0 ? 0.5 : 0.25, l == 0 ? uv : uv2, e * 2.0, k, n);
            if (z >= 0.0 && z < best && (l == 0 || k.a > 0.5)) { best = z; alb = k.rgb; nor = transpose(mat[id]) * (transpose(m) * n); }
        }
    }
    return best > 1e8 ? -1.0 : best;
}
// 열차 칸 (상자): 카메라 기준
float cart(vec3 ro, vec3 rd, vec3 c, vec3 b, out vec3 nor) {
    vec3 o = ro - c, inv = 1.0 / rd, t0 = (-b * sign(rd) - o) * inv, t1 = (b * sign(rd) - o) * inv; float n = max(max(t0.x, t0.y), t0.z), f = min(min(t1.x, t1.y), t1.z);
    nor = vec3(0); if (n > f || n < 0.0) return -1.0;
    nor = -sign(rd) * step(t0.yzx, t0.xyz) * step(t0.zxy, t0.xyz); return n;
}


// Continuous, antialiased ribbon edges. Each sleeper has a fixed world index.
float segment(vec2 p,vec2 a,vec2 b){
    vec2 v=b-a;
    return length(p-a-v*sat(dot(p-a,v)/max(dot(v,v),1e-7)));
}
vec2 projectRail(vec3 v,mat3 axes){
    vec3 q=axes*v;
    return q.xy/max(q.z,0.08);
}
vec3 track(vec2 uv,vec3 ro,vec3 rd,mat3 axes,float px,vec3 col){
    // Grow the next segment ahead of the lead cart, including from the last seat.
    float front=6.85+1.85*max(0.,Boom.w-1.)+.77*sin(2.5*t);
    float end=1.0-ease(18.2,19.4,t);
    for(int i=0;i<13;i++){
        float gz=-D(gateT(i)),dz=camZ-gz;
        if(dz<=0.0 || dz>=55.0 || rd.z>=-0.001)continue;
        vec2 q=(ro+rd*(-dz/rd.z)-P(gz)).xy-vec2(0,1.25);
        float radius=i==12?3.5:3.0;
        float d=abs(length(q)-radius);
        float w=max(.008,px*dz);
        float rim=1.0-smoothstep(.045,.055+w,d);
        float bead=length(vec2(d,sin(atan(q.y,q.x)*8.0)*.45));
        vec3 light=hue(i);
        col+=(light*(.63*rim+.25*exp(-6.0*d))+GOLD*exp(-15.0*bead))*(1.0-ease(27.0,55.0,dz));
    }
    if(end<=0.0)return col;
    float line=0.0,tie=0.0,gem=0.0,halo=0.0;
    for(int j=0;j<25;j++){
        if(float(j)>front+2.)break;
        float z=ceil(camZ)-float(j),a=camZ-z;
        float k=(1.0-ease(front-1.36,front+1.36,a+.5))*end;
        if(k<.001 || a<-.99)continue;
        vec3 A=P(z)-ro,B=P(z-1.0)-ro;
        vec3 H=(A+B)*.5;
        H.y-=.78*(1.0-k)*(1.0-k);
        float tilt=(mod(z,2.)-.5)*1.36*(1.-k);
        vec3 side=vec3(cos(tilt),sin(tilt),0.);
        vec3 halfRail=(B-A)*(.09+.41*k);
        float inv=1./max(.8,a+.5);
        float w=.078*k*inv;
        for(int n=0;n<2;n++){
            vec3 mid=H+side*(n==0?-1.03:1.03);
            float d=segment(uv,projectRail(mid-halfRail,axes),projectRail(mid+halfRail,axes));
            line=max(line,k*(1.-smoothstep(w,w+px,d)));
            halo=max(halo,k*exp(-d/(.014+.022*inv)));
        }
        vec2 m=projectRail(H,axes);
        float d=segment(uv,projectRail(H-side*1.18*k,axes),projectRail(H+side*1.18*k,axes));
        tie=max(tie,k*(1.-smoothstep(w*.72,w*.72+px,d)));
        vec2 q=abs(uv-m);
        gem=max(gem,k*(1.-smoothstep(w*2.,w*2.+px,q.x+q.y)));
    }
    col=mix(col,vec3(1.,.62,.095),tie);
    col=mix(col,vec3(1.,.85,.26),line);
    return col+vec3(1.,.52,.035)*halo*.65+vec3(.9,.88,.58)*gem;
}
vec3 scene(vec2 sc) {
    camZ=-D(t)+1.85*max(0.,Boom.w-1.);
    pose();
    vec3 ro=P(camZ)+vec3(1.23*stepOut,2.68+.38*stand,0);
    vec3 f=normalize(P(camZ-2.4)+vec3(1.23*stepOut,1.94+.38*stand,0)-ro);
    float roll=.35*(X(camZ-4.)-2.*X(camZ)+X(camZ+4.));
    vec3 r=normalize(cross(f,vec3(sin(roll),cos(roll),0))),u=cross(r,f);
    float zoom=1.43-.18*stand;
    vec2 uv=sc*vec2(T.z,1.)/zoom;
    float px=max(fwidth(uv.y),.001);
    vec3 rl=normalize(vec3(uv,-1.));
    vec3 rd=normalize(r*uv.x+u*uv.y+f);
    vec2 sky=vec2(fract(atan(rd.x,rd.z)/(2.*PI)+.5+.0005*t),.5-asin(clamp(rd.y,-1.,1.))/PI);
    vec3 col=textureLod(TexC,sky,0.).rgb;
    col=track(uv,ro,rd,transpose(mat3(r,u,f)),px,col);
    // View in the train frame, pitched down over the rider's shoulders.
    vec3 ray=normalize(vec3(rl.x,.955*rl.y+.296*rl.z,.955*rl.z-.296*rl.y));
    float z=1e9;
    vec3 a,b;
    for(int i=0;i<N;i++){
        float k=person(i,vec3(0),ray,a,b);
        if(k>0. && k<z){
            z=k;
            col=a*(.69+.32*max(b.y,0.)+.15*b.z)+GOLD*.065;
        }
        vec3 origin=-seat[i];
        if(cart(origin,ray,vec3(0,-.23,0),vec3(.79,.42,.77),b)<0.)continue;
        for(int j=0;j<4;j++){
            vec3 c=j==0?vec3(0,-.43,0):j==1?vec3(0,-.22,.63):vec3(j==2?-.68:.68,-.17,0);
            vec3 e=j==0?vec3(.76,.15,.72):j==1?vec3(.74,.23,.09):vec3(.075,.31,.72);
            k=cart(origin,ray,c,e,b);
            if(k<=0. || k>=z)continue;
            z=k;
            vec3 q=abs(origin+ray*k-c);
            float star=q.x+q.y;
            bool trim=j==0 || q.y>e.y-.065 || q.x> .68 || (j==1 && star<.18);
            col=trim?mix(vec3(.96,.52,.045),vec3(1.,.91,.43),.45+.42*b.y+.12*cos(19.*q.x)):vec3(.065,.104,.24);
            if(j==1 && star<.145)col=min(q.x+q.y*.2,q.y+q.x*.2)<.032?vec3(1.,.96,.69):vec3(.10,.09,.24);
        }
    }
    if(stand>0. && ray.y<0.){
        float k=(-2.4-.38*stand)/ray.y;
        vec2 q=(ray*k).xz+vec2(1.23*stepOut,-.46*stepOut);
        if(k<z && q.x>.78 && q.x<4.8 && q.y> -22.){
            vec2 grid=abs(fract(q)-.5);
            float trim=1.-smoothstep(.02,.05,min(abs(q.x-.86),abs(q.x-4.72)));
            col=mix(col,vec3(.11,.14,.29)+GOLD*(trim+.32*smoothstep(.46,.5,max(grid.x,grid.y))),stand);
        }
    }
    return col;
}
void main(){
    t=T.x;
    fragColor=vec4(scene(texCoord*2.-1.),1.);
}

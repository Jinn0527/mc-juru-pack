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

float camZ,leadZ,tailZ;
const float GAP=2.25;
// ───────────── 앞자리 사람들 (카메라 기준) ─────────────
vec3 pos[9]; mat3 mat[9];
vec3 seat[9];
mat3 trackAxes(float z) {
    vec3 back=normalize(P(z+.5)-P(z-.5));
    vec3 right=normalize(cross(vec3(0,1,0),back));
    return mat3(right,cross(back,right),back);
}
mat3 carAxes[9];
void pose(vec3 eye,mat3 train) {
    N = min(int(Boom.w + .5),9);
    float drop=sat((Y(camZ)-Y(camZ-6.))*.25);
    for(int i=0;i<N;i++){
        float z=leadZ+float(i/2)*GAP;
        mat3 axes=trackAxes(z);
        carAxes[i]=transpose(axes)*train;
        seat[i]=transpose(train)*(P(z)+axes[1]*.58-eye);
        float side=i%2==1?.51:(i==N-1?0.:-.51);
        pos[i]=vec3(side,0.,0.);
        mat[i]=transpose(turn(vec3(-.08*drop,PI,.025*sin(t*1.7+float(i)))));
    }
}
float person(int id, vec3 ro, vec3 rd, out vec3 alb, out vec3 nor) {
    vec3 o = ro - pos[id]; float b = dot(o, rd), c = dot(o, o) - 1.75;
    if (b * b < c || -b + 1.4 < 0.0) return -1.0;
    who = id; bool slim = skinAt(ivec2(0)).r > 0.5; float arm = slim ? 3.0 : 4.0, best = 1e9, f = float(id), h = hash11(f * 7.1 + 3.0);
    vec3 r0 = mat[id] * o / SIZE, d0 = mat[id] * rd / SIZE;
    float up = sat((P(camZ - 6.0).y - P(camZ).y) * -0.3 + (h > 0.5 ? 0.2 : 0.0)) * (1.-ease(16.9,18.5,t)), wave = 0.25 * sin(t * 8.0 + f * 2.0);
    for (int i = 0; i < 6; i++) {
        vec3 ctr, e, piv, ang; vec2 uv, uv2;
        if (i == 0) { ctr = vec3(0, 12, 0); e = vec3(4); uv = vec2(0); uv2 = vec2(32, 0); piv = vec3(0, 8, 0); ang = vec3(-0.1 + 0.08 * sin(t * 0.9 + f), 0.25 * sin(t * 0.5 + f * 2.4), 0.0); }
        else if (i == 1) { ctr = vec3(0, 2, 0); e = vec3(4, 6, 2); uv = vec2(16, 16); uv2 = vec2(16, 32); piv = vec3(0); ang = vec3(0); }
        else if (i == 2) { ctr = vec3(-4.0 - arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(40, 16); uv2 = vec2(40, 32); piv = vec3(-5, 6, 0); ang = mix(vec3(-.6, 0, -0.1), vec3(-2.8 + wave, 0, 0.15), sat(up)); }
        else if (i == 3) { ctr = vec3(4.0 + arm * 0.5, 2, 0); e = vec3(arm * 0.5, 6, 2); uv = vec2(32, 48); uv2 = vec2(48, 48); piv = vec3(5, 6, 0); ang = mix(vec3(-.6, 0, 0.1), vec3(-2.8 - wave, 0, -0.15), sat(up)); }
        else if (i == 4) { ctr = vec3(-2, -10, 0); e = vec3(2, 6, 2); uv = vec2(0, 16); uv2 = vec2(0, 32); piv = vec3(-2, -4, 0); ang = vec3(-1.45, 0, -0.05); }
        else { ctr = vec3(2, -10, 0); e = vec3(2, 6, 2); uv = vec2(16, 48); uv2 = vec2(0, 48); piv = vec3(2, -4, 0); ang = vec3(-1.45, 0, 0.05); }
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
// Intersect each hoop in its own track frame and compare with the nearest solid hit.
vec3 hoops(vec3 ro,vec3 rd,float depth,float px,vec3 col){
    for(int i=0;i<13;i++){
        float gz=-D(gateT(i));
        if(abs(ro.z-gz)>57.)continue;
        mat3 frame=trackAxes(gz);
        float denom=dot(rd,frame[2]);
        if(abs(denom)<.0001)continue;
        vec3 local=transpose(frame)*(ro-P(gz));
        float dz=-local.z/denom;
        if(dz<=.05 || dz>=min(depth,55.))continue;
        vec2 q=local.xy+dz*(transpose(frame)*rd).xy-vec2(0,1.25);
        float radius=i==12?3.5:3.0;
        float d=abs(length(q)-radius);
        float w=max(.008,px*dz);
        float rim=1.0-smoothstep(.045,.055+w,d);
        float bead=length(vec2(d,sin(atan(q.y,q.x)*8.0)*.45));
        vec3 light=hue(i);
        col+=(light*(.63*rim+.25*exp(-6.0*d))+GOLD*exp(-15.0*bead))*(1.0-ease(27.0,55.0,dz));
    }

    return col;
}
vec3 track(vec2 uv,vec3 ro,vec3 rd,mat3 axes,float px,vec3 col){
    // Grow the next segment ahead of the lead cart, including from the last seat.
    float front=mix(6.85+.77*sin(2.5*t),8.,ease(17.1,18.55,t))+camZ-leadZ;

    // Fixed world-space constellations. Starlight leads the continuous gold ribbons.
    vec3 amber=vec3(1.,.47,.032),sun=vec3(1.,.80,.22);
    float core=0.,aura=0.,stars=0.,thread=0.;
    for(int j=0;j<28;j++){
        if(float(j)>front+4.)break;
        float z=ceil(camZ)-float(j),a=camZ-z;
        vec3 A=P(z)-ro,B=P(z-1.)-ro;
        vec3 sideA=trackAxes(z)[0]*1.11,sideB=trackAxes(z-1.)[0]*1.11;
        float inv=1./max(1.6,(axes*A).z);
        float appear=1.-smoothstep(front-1.8,front+2.9,a);
        float alive=smoothstep(-.85,1.45,a)*appear;
        float wave=smoothstep(front-2.2,front+.5,a)*appear;
        if(appear<.001)continue;
        for(int n=0;n<2;n++){
            float signX=n==0?-1.:1.;
            vec2 p0=projectRail(A+sideA*signX,axes),p1=projectRail(B+sideB*signX,axes);
            vec2 v=p1-p0;
            float h=sat(dot(uv-p0,v)/max(dot(v,v),1e-8));
            float d=length(uv-p0-h*v);
            float light=(1.-smoothstep(front-2.6,front+.65,a+h))*smoothstep(-.7,1.6,a+h);
            float w=(.026+.067*light)*inv;
            core=max(core,light*(1.-smoothstep(w,w+px,d)));
            aura=max(aura,light*(.67*exp(-d/(.17*inv+px))+.44*exp(-d/(.45*inv+px))));
            vec2 q=abs(uv-p0)/inv;
            float crossStar=min(q.x+q.y*.14,q.y+q.x*.14);
            float glow=exp(-length(q)*5.5)+exp(-crossStar*13.-length(q)*1.8);
            stars=max(stars,glow*(alive*.65+wave*2.));
            for(int m=0;m<3;m++){
                float id=z*9.+float(m)+float(n)*3.;
                float phase=hash11(id+7.);
                vec2 seed=p0+vec2((hash11(id)-.5)*1.3,phase+.15)*inv*(1.-alive);
                float speck=length(uv-seed);
                stars=max(stars,(wave+alive*(1.-alive))*(1.-smoothstep(.022*inv,.05*inv+px,speck)));
            }
        }
        // Both ends of a sleeper share the same station along the route.
        vec2 a0=projectRail(A-1.27*sideA,axes),a1=projectRail(A+1.27*sideA,axes);
        float line=segment(uv,a0,a1);
        thread=max(thread,alive*(1.-smoothstep(.046*inv,.046*inv+px,line)));
    }
    col+=amber*(aura*.93+thread*1.15)+sun*stars;
    return mix(col,vec3(1.,.9,.45),core*.9)+vec3(1.,.92,.65)*stars*.52;

}
vec3 scene(vec2 sc) {
    int viewer=int(S.x+.5);
    leadZ=-D(t)-2.35;
    tailZ=leadZ+GAP*floor((Boom.w-1.)*.5);
    camZ=tailZ+2.4;
    float ownZ=leadZ+GAP*float(viewer/2);
    float dock=ease(16.7,18.88,t);
    float baseZ=mix(tailZ,ownZ,dock);
    mat3 train=trackAxes(baseZ);
    float sweep=cos(PI*ease(.15,16.75,t));
    float width=3.1+.15*Boom.w;
    vec3 chase=vec3(width*sweep,2.85+.15*Boom.w,3.55+1.1*(1.-sweep*sweep));
    vec3 landing=vec3(-3.7,3.65,3.65);
    vec3 eye=mix(chase,landing,dock);
    eye.y+=.28*sin(PI*dock);
    vec3 ro=P(baseZ)+train*eye;
    pose(ro,train);
    vec3 target=P(mix(tailZ,leadZ,.46)-1.9)+vec3(0,1.38,0);
    target=mix(target,P(ownZ)+train*vec3(0.,1.03,-.75),dock);
    vec3 f=normalize(target-ro);
    vec3 r=normalize(cross(f,train[1])),u=cross(r,f);
    float zoom=1.34;
    vec2 uv=sc*vec2(T.z,1.)/zoom;
    float px=max(fwidth(uv.y),.001);
    vec3 rd=normalize(r*uv.x+u*uv.y+f);
    vec2 sky=vec2(fract(atan(rd.x,rd.z)/(2.*PI)+.5+.0005*t),.5-asin(clamp(rd.y,-1.,1.))/PI);
    vec3 col=textureLod(TexC,sky,0.).rgb;
    col=track(uv,ro,rd,transpose(mat3(r,u,f)),px,col);
    // View in the train frame, pitched down over the rider's shoulders.
    vec3 ray=transpose(train)*rd;
    float z=1e9;
    vec3 a,b;
    for(int i=0;i<N;i++){
        vec3 origin=carAxes[i]*(-seat[i]),localRay=carAxes[i]*ray;
        float k=person(i,origin,localRay,a,b);
        if(k>0. && k<z){
            z=k;
            col=a*(.69+.32*max(b.y,0.)+.15*b.z)+GOLD*.065;
        }
        if(i%2==1 || cart(origin,localRay,vec3(0,-.22,0),vec3(1.21,.39,.76),b)<0.)continue;
        for(int j=0;j<5;j++){
            vec3 c=j==0?vec3(0,-.43,0):(j==1 || j==4)?vec3(0,-.22,j==1?.63:-.63):vec3(j==2?-1.12:1.12,-.17,0);
            vec3 e=j==0?vec3(1.20,.15,.72):(j==1 || j==4)?vec3(1.10,.23,.09):vec3(.075,.31,.72);
            k=cart(origin,localRay,c,e,b);
            if(k<=0. || k>=z)continue;
            z=k;
            vec3 q=abs(origin+localRay*k-c);
            // Burnished metal, a continuous lit lip and an inset compass rose.
            float along=abs(b.z)>.5?q.x:q.z;
            float extent=abs(b.z)>.5?e.x:e.z;
            float edge=min(e.y-q.y,extent-along);
            float shine=.5+.5*cos(8.*along+4.*q.y+2.*localRay.x);
            vec3 bronze=vec3(.77,.32,.025), gold=vec3(1.,.74,.15), light=vec3(1.22,.98,.52);
            col=mix(bronze,gold,.24+.52*shine+.2*b.z);
            if(j==0)col=mix(bronze,gold,.18+.45*shine);
            if(edge<.065 || b.y>.5)col=mix(gold,light,.42+.5*shine);
            if(edge<.018)col=light;
            if(j!=0 && abs(b.y)<.5){
                float diamond=along+q.y;
                if(diamond<.198)col=diamond>.16?light:bronze;
                if(min(along+.21*q.y,q.y+.21*along)<.034)col=light;
                if(abs((extent-.125)-along)<.025 && q.y<.03)col=light;
            }
        }
    }
    return hoops(ro,rd,z,px,col);
}
void main(){
    t=T.x;
    fragColor=vec4(scene(texCoord*2.-1.),1.);
}

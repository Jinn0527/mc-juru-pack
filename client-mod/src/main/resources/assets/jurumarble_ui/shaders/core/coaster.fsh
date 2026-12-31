#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>

// The night our wishes came home. Boom.z = brake cue, Boom.w = riders.
uniform sampler2D TexC;
uniform sampler2D TexA;     // 스킨 0~4
uniform sampler2D TexB;     // 스킨 5~9
uniform sampler2D TexD;     // 장면 직전 화면

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

int who = 0;
vec4 skinAt(ivec2 p) { p.x += (who % 5) * 64; return who < 5 ? texelFetch(TexA, p, 0) : texelFetch(TexB, p, 0); }
#include <jurumarble_ui:body.glsl>

const float SIZE = 1.8 / 32.0, START = 0.0;
const vec3 GOLD = vec3(1.0, 0.80, 0.42);

float t;
int N;

// ───────────── 길 ─────────────
// Track height is measured from the reflecting water. Tangents flatten at the dial.
float X(float z) { return 5.5*sin(z*.043)+1.3*sin(z*.092+1.3); }
float Y(float z) { return .74 + .23*sin(z*.072) + 23.5*ease(77.,183.,-z); }
vec3 P(float z) { return vec3(X(z), Y(z), z); }

float ARRIVE() { return Boom.z; }
// 달린 거리: 출발 → 점점 빨라짐 → 도착하며 천천히 멈춤
float D(float x) {
    float u = max(x - START, 0.0), a = ARRIVE() - START;
    if (u < a) return 9.0 * u + 0.18 * u * u;
    float v = 9.0 + 0.36 * a, k = 2.6, w = min(u - a,1.65);
    return 9.0 * a + 0.18 * a * a + v * (1.0 - exp(-k * w)) / k;
}
float leadZ,tailZ;
const float GAP=2.25;
// ───────────── 탑승자와 객차 ─────────────
vec3 pos[9]; mat3 mat[9];
vec3 seat[9];
mat3 trackAxes(float z) {
    vec3 back=normalize(P(z+.5)-P(z-.5));
    vec3 right=normalize(cross(vec3(0,1,0),back));
    return mat3(right,cross(back,right),back);
}
mat3 carAxes[9];
void pose() {
    N = min(int(Boom.w + .5),9);
    for(int i=0;i<N;i++){
        float z=leadZ+float(i/2)*GAP;
        mat3 axes=trackAxes(z);
        carAxes[i]=transpose(axes);
        seat[i]=P(z)+axes[1]*.84;
        float side=i%2==1?.54:(i==N-1?0.:-.54);
        pos[i]=vec3(side,.22,.17);
        mat[i]=transpose(turn(vec3(-.045,PI,.025*sin(t*1.7+float(i)))));
    }
}
float person(int id, vec3 ro, vec3 rd, out vec3 alb, out vec3 nor) {
    vec3 o = ro - pos[id]; float b = dot(o, rd), c = dot(o, o) - 1.75;
    if (b * b < c || -b + 1.4 < 0.0) return -1.0;
    who = id; bool slim = skinAt(ivec2(0)).r > 0.5; float arm = slim ? 3.0 : 4.0, best = 1e9, f = float(id), h = hash11(f * 7.1 + 3.0);
    vec3 r0 = mat[id] * o / SIZE, d0 = mat[id] * rd / SIZE;
    // A glance and a small, staggered nod as the two passengers recognise the light.
    float moment=t-.32*mod(f,2.)-.19*h;
    float glance=ease(7.52,8.29,moment)*(1.-ease(9.32,10.21,moment));
    float nod=sin(PI*ease(8.36,9.18,moment));
    float turnIn=pos[id].x*1.29*glance;
    float up=.12+.19*ease(10.,12.,t)*(1.-ease(13.,14.9,t));
    float wave=.12*sin(t*2.1+f);
    for (int i = 0; i < 6; i++) {
        vec3 ctr, e, piv, ang; vec2 uv, uv2;
        if (i == 0) { ctr = vec3(0, 12, 0); e = vec3(4); uv = vec2(0); uv2 = vec2(32, 0); piv = vec3(0, 8, 0); ang = vec3(-.09 + .045*sin(t*.9+f) + .28*nod - .16*ease(10.,13.,t), turnIn + .09*sin(t*.6+f), .035*glance); }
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
// Shared with the platform's item model. Axis 1/2 denotes a 45 degree X/Z rotation.
struct CoachPart { vec3 center; vec3 halfSize; vec3 paint; int axis; int finish; };
#include <jurumarble_ui:starliner.glsl>

float hitBox(vec3 origin, vec3 inv, vec3 extent, out vec3 normal) {
    vec3 middle=-origin*inv, radius=extent*abs(inv);
    vec3 lo=middle-radius, hi=middle+radius;
    float d=max(max(lo.x,lo.y),lo.z);
    if(d<0. || d>min(min(hi.x,hi.y),hi.z))return -1.;
    normal=-sign(inv)*step(lo.yzx,lo)*step(lo.zxy,lo);
    return d;
}
vec3 inverseRay(vec3 ray) {
    return mix(vec3(-1.),vec3(1.),step(vec3(0.),ray))/max(abs(ray),vec3(1e-7));
}
void coach(vec3 origin,vec3 ray,inout float depth,inout vec3 col) {
    vec3 normal,inv=inverseRay(ray);
    float entry=hitBox(origin-vec3(0,-.22,.21),inv,vec3(1.33,.64,1.22),normal);
    if(entry<0. || entry>=depth)return;
    mat2 tilt=mat2(.707107,-.707107,.707107,.707107);
    vec3 invX=inverseRay(vec3(ray.x,tilt*ray.yz));
    vec3 invZ=inverseRay(vec3(tilt*ray.xy,ray.z));
    int hit=-1;
    vec3 surface=vec3(0);
    for(int j=0;j<COACH.length();j++){
        CoachPart part=COACH[j];
        vec3 p=origin-part.center;
        if(part.axis==1)p.yz=tilt*p.yz;
        if(part.axis==2)p.xy=tilt*p.xy;
        float d=hitBox(p,part.axis==0?inv:part.axis==1?invX:invZ,part.halfSize,normal);
        if(d<=0. || d>=depth)continue;
        depth=d;hit=j;surface=normal;
    }
    if(hit<0)return;
    CoachPart part=COACH[hit];
    if(part.axis==1)surface.yz=transpose(tilt)*surface.yz;
    if(part.axis==2)surface.xy=transpose(tilt)*surface.xy;
    vec3 p=origin+depth*ray;
    float rim=pow(1.-sat(dot(surface,-ray)),3.);
    float light=.73+.26*surface.y+.08*surface.z-.08*surface.x;
    float warm=1.-smoothstep(-.78,-.23,p.y);
    vec3 paint=part.paint*light+GOLD*(.12*warm+.045*rim);
    if(part.finish==1){
        float gleam=pow(.5+.5*cos(dot(abs(p),vec3(7.,3.,6.))+3.*ray.x),4.);
        paint=part.paint*(.91+.28*surface.y)+vec3(.36,.34,.24)*(gleam+.38*rim);
    }
    if(part.finish==2)paint=vec3(1.,.96,.73);
    // Warm spill from the nearest corner lantern and inlaid diamond.
    vec3 q=abs(p);
    float lamp=min(length(q-vec3(1.18,.348,.79)),length(q-vec3(1.306,.018,0)));
    lamp=min(lamp,length(vec3(min(q.x,abs(q.x-.82)),q.y-.035,q.z-.972)));
    col=paint+vec3(1.,.54,.14)*(.44*exp(-11.*lamp));
}
#include <jurumarble_ui:homebound.glsl>

// The very same cloud field used by the world-to-film transition.
vec3 cloudBank(vec3 ro, vec3 rd, float hit, vec3 col) {
    if(t>6.8)return col;
    float density=0., light=0.;
    vec3 base=P(-7.)+vec3(0.,1.65,0.);
    for(int j=0;j<17;j++){
        float i=float(j);
        vec3 c=base+vec3(19.*sin(2.4*i),5.2*cos(i*1.51)-2.,5.*sin(i*3.17)+2.);
        vec3 size=vec3(9.+3.*cos(i),6.+2.5*sin(i*1.78),6.);
        if(j==0){c=base;size=vec3(12.,9.,9.);}
        if(j>12){
            c=base+vec3(12.*sin(i*1.7),-9.,-10.-float(j-13)*5.);
            size=vec3(13.,6.,9.);
        }
        vec3 p=(ro-c)/size,d=rd/size;
        float k=dot(d,d),u=-dot(p,d)/k;
        vec3 closest=p+d*u;
        float q=1.-dot(closest,closest);
        if(q<=0.)continue;
        float h=sqrt(q/k);
        float nearD=max(0.,u-h), farD=min(hit,u+h);
        if(farD<=nearD)continue;
        vec3 local=p+d*nearD;
        float billow=textureLod(TexD,.5+.24*local.xy+.09*local.z,0.).r;
        float a=(farD-nearD)*smoothstep(.0,.55,q+(billow-.77)*.48);
        density+=a;
        light+=a*clamp(.42+.34*local.y+.95*(billow-.68)+.14*cos(i),0.,1.);
    }
    vec3 mist=mix(vec3(.63,.71,.80),vec3(1.,.93,.84),light/max(.001,density));
    // Match the warm overhead bank on the first frames out of the station.
    mist=mix(mist,mix(vec3(.65,.70,.77),vec3(1.,.95,.87),light/max(.001,density)),smoothstep(.04,.32,rd.y));
    float weight=(1.-exp(-density*mix(2.8,.34,smoothstep(0.,1.25,t))))*(1.-smoothstep(5.,6.8,t));
    return mix(col,mist,weight);
}
void railway(vec3 ro,vec3 rd,float px,int omit,out float depth,inout vec3 col){
    vec3 a,b;
    depth=1e9;
    for(int i=0;i<N;i++){
        vec3 origin=carAxes[i]*(ro-seat[i]),localRay=carAxes[i]*rd;
        float k=-1.;
        if(i!=omit)k=person(i,origin,localRay,a,b);
        if(k>0. && k<depth){
            depth=k;
            float rim=pow(1.-sat(dot(b,-localRay)),3.);
            float glow=ease(13.,17.8,t);
            vec3 key=normalize(vec3(.36,.84,-.59));
            col=a*(vec3(.66,.68,.76)+vec3(.39,.34,.28)*max(0.,dot(b,key)))
                +GOLD*(.055+.14*glow*max(0.,-b.z))+vec3(.22,.17,.13)*rim;
        }
        if(i%2==0)coach(origin,localRay,depth,col);
    }
    col+=railLight(ro,rd,px,depth);
}

// Shot changes leave the train at exactly the same point along its path.
void carriageCamera(int viewer,int view,out vec3 ro,out vec3 target,out float zoom,out int omit){
    float ownZ=leadZ+GAP*float(viewer/2), mid=.5*(leadZ+tailZ);
    mat3 back=trackAxes(tailZ);
    omit=-1;
    if(t<4.46){
        // Come out of the station clouds sitting in the viewer's actual seat.
        float lift=ease(.57,2.24,t), pull=ease(1.15,4.97,t);
        float side=viewer%2==0?-.54:.54;
        // In inverted third person, cut while still in the cloud. Interpolating from
        // the nose to the tail through the riders would roll the horizon over them.
        if(view==3 && t<1.72){
            ro=P(ownZ)+trackAxes(ownZ)*vec3(.11*t,3.45+.22*t,-3.15);
            target=P(ownZ)+vec3(0.,1.57,0.);
            zoom=1.56;
            return;
        }
        mat3 own=trackAxes(ownZ);
        vec3 aboard=view==1?vec3(side,1.70,.21):vec3(0.,3.45,3.15);
        if(view==1 && lift<.52)omit=viewer;
        aboard.y+=lift*(view==1?1.51:.64);
        vec3 chase=P(tailZ)+back*vec3(3.87,3.12,5.08);
        ro=mix(P(ownZ)+own*aboard,chase,pull);
        vec3 gaze=view==1?P(ownZ)+own*vec3(side,1.94+1.2*lift,-6.):P(ownZ)+own*vec3(0.,1.61+1.75*lift,-3.15);
        target=mix(gaze,P(mid-2.6)+vec3(0,2.57,0),pull);
        zoom=1.56+.34*pull;
    } else if(t<7.6){
        // A low dolly runs parallel to the lake. Leave room for the whole reflection.
        float q=(t-4.46)/3.14;
        vec3 eye=vec3(7.12+.52*Boom.w,1.28+.74*q,3.63-9.1*q);
        ro=P(mid)+trackAxes(mid)*eye;
        target=P(mid-.7)+vec3(0.,.11+.15*q,0.);
        zoom=2.16+.36*q;
    } else if(t<10.36) {
        // Across the front row; the small turn of the head is legible here.
        float q=(t-7.6)/2.76;
        mat3 front=trackAxes(leadZ);
        ro=P(leadZ)+front*vec3(1.23-1.99*q,1.56+.48*q,-3.14+.54*q);
        target=P(leadZ)+front*vec3(0.,1.41,.18);
        zoom=2.96+.39*q;
    } else if(t<13.89) {
        float q=(t-10.36)/3.53;
        vec3 offset=vec3(12.52+1.28*q,-2.42+7.38*q,-5.32+14.35*q);
        ro=P(mid)+offset;
        target=P(mid-1.61)+vec3(0.,2.71,0.);
        zoom=2.48-.51*q;
    } else {
        // Approach the face of the clock from behind the last coach.
        float q=ease(13.6,19.83,t);
        ro=P(tailZ)+vec3(6.83-5.82*q,3.39+1.15*q,8.31-3.12*q);
        target=mix(P(leadZ-5.)+vec3(0.,3.3,0.),clockCentre(),.31+.69*q);
        zoom=1.95-.67*q;
    }
}
vec3 scene(vec2 sc) {
    int viewer=max(0,int(S.x+.5)), view=int(S.z+.5);
    leadZ=-D(t)-2.35;
    tailZ=leadZ+GAP*floor((Boom.w-1.)*.5);
    vec3 ro,target;
    float zoom;
    int omit;
    carriageCamera(viewer,view,ro,target,zoom,omit);
    pose();
    vec3 f=normalize(target-ro);
    vec3 r=normalize(cross(f,vec3(0,1,0))),u=cross(r,f);
    vec2 uv=sc*vec2(T.z,1.)/(zoom*min(1.,T.z/1.74));
    float px=max(fwidth(uv.y),.0004);
    vec3 rd=normalize(r*uv.x+u*uv.y+f);
    vec3 col;
    float z;
    if(rd.y<-.001 && ro.y<15.) {
        vec3 at=ro-rd*ro.y/rd.y;
        // Distortion is attached to the water surface, not the frame.
        vec2 rip=at.xz*vec2(2.7,6.2);
        float small=noise2(rip+.88*t)-.5;
        float swell=noise2(.47*rip-.53*t)-.5;
        float roll=.013*(small+.56*swell);
        vec3 d=normalize(vec3(rd.x+.54*roll,abs(rd.y+roll),rd.z));
        vec3 mirror=vec3(ro.x,-ro.y,ro.z);
        col=landscape(mirror,d,px);
        railway(mirror,d,px,omit,z,col);
        col+=runners(mirror,d,r,u,z,px);
        col=col*vec3(.58,.62,.75)*(.88+.35*small)+vec3(.018,.027,.069);
        col+=pow(max(0.,small*1.6),6.)*ICE*.32;
        if(ro.y>4.9)col=mix(col,landscape(ro,rd,px),ease(4.9,15.,ro.y));
    } else col=landscape(ro,rd,px);
    railway(ro,rd,px,omit,z,col);
    col+=runners(ro,rd,r,u,z,px);
    if(view>0)col=cloudBank(ro,rd,z,col);
    if(view==3)col=mix(col,vec3(.88,.84,.86),1.-ease(0.,.43,abs(t-1.72)));
    // Short veil of reflected light on the cut from the bow to the climb.
    float mist=exp(-pow(abs(t-10.36)*5.6,2.));
    col+=mix(ICE,HONEY,.46)*mist*.34*exp(-1.44*abs(sc.y+.23));
    float returnLight=ease(18.17,19.91,t);
    col=mix(col,vec3(.98,.87,.72),returnLight*.91);
    col*=1.-.16*dot(sc,sc);
    return col;
}
void main(){
    t=T.x;
    fragColor=vec4(scene(texCoord*2.-1.),1.);
}

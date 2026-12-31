#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>
uniform sampler2D TexA;
uniform sampler2D TexB;
layout(location=0) in vec2 texCoord;
layout(location=0) out vec4 fragColor;
float surfaceDistance(vec2 uv){
    float d=texelFetch(TexB,clamp(ivec2(uv*textureSize(TexB,0)),ivec2(0),textureSize(TexB,0)-1),0).r;
    return length(placeAt(uv,d));
}

// All samples are station-relative, including those directly on the rails.
float field(vec3 p){
    vec3 cell=floor(p),f=fract(p);
    f=f*f*(3.-2.*f);
    vec2 xy=mod(cell.xy+vec2(37.,17.)*cell.z,256.)+f.xy+.5;
    vec2 n=textureLod(TexA,xy/256.,0.).rg;
    return mix(n.r,n.g,f.z);
}
float merge(float a,float b){
    float k=max(1.9-abs(a-b),0.);
    return max(a,b)+k*k*.13158;
}
float mass(vec3 p){
    // Overlapping thermal towers merge into a common layer across the level track.
    vec3 q=p*.15;
    float coarse=field(q+12.34)-.5;
    float fine=field(q*2.19+31.1)-.5;
    vec3 a=p+vec3(1.7*fine,2.5*coarse,1.9*coarse);
    float deck=min(-3.9+.21*(a.z-24.)-a.y,a.z-19.);
    float core=min(a.z-46.,18.+.86*(a.z-46.)-a.y);
    float d=merge(deck,core);
    d=merge(d,12.-length(a-vec3(-5.,7.,52.)));
    d=merge(d,8.-length(a-vec3(4.,12.,51.)));
    d=merge(d,6.2-length(a-vec3(-3.,15.,50.)));
    d=merge(d,6.-length(a-vec3(2.,6.,45.)));
    d=merge(d,4.8-length(a-vec3(-3.,4.,43.)));
    d=merge(d,13.-length(a-vec3(17.,6.,40.)));
    d=merge(d,9.-length(a-vec3(-13.,5.,36.)));
    d=merge(d,6.-length(a-vec3(-12.,12.,37.)));
    d=merge(d,7.-length(a-vec3(12.,1.,30.)));
    d=merge(d,5.2-length(a-vec3(8.,4.,35.)));
    d=merge(d,5.-length(a-vec3(-8.,0.,29.)));
    d=merge(d,min(abs(a.x)-17.,12.-a.y));
    return min(p.z-18.,d+coarse*3.8+fine*2.2);
}
void main(){
    vec3 eye=Cam.xyz,ray=normalize(placeAt(texCoord,.01));
    float endD=min(82.,surfaceDistance(texCoord));
    float beginD=0.;
    if(eye.z<18.){
        if(ray.z<=0.){fragColor=vec4(0);return;}
        beginD=(18.-eye.z)/ray.z;
    }else if(ray.z<0.)endD=min(endD,(18.-eye.z)/ray.z);
    if(endD<=beginD){fragColor=vec4(0);return;}
    float stepD=clamp((endD-beginD)/66.,.1,1.05);
    float offset=.37+.26*hash21(gl_FragCoord.xy);
    float through=1.,dist=beginD;
    vec3 sum=vec3(0.);
    const vec3 sun=vec3(-.48,.78,.4);
    for(int i=0;i<86;i++){
        if(dist>=endD || through<.009)break;
        float ds=min(stepD,endD-dist);
        vec3 p=eye+ray*(dist+ds*offset);
        float m=mass(p);
        dist+=ds;
        if(m< -3.)continue;
        float detail=(field(p*.49)-.5)*2.8+(field(p*1.19)-.5)*1.35+(field(p*2.8)-.5)*.55;
        float density=smoothstep(-1.7,3.2,m+detail);
        float light=clamp(.49+.115*(m-mass(p+sun*3.))-.016*max(m,0.)+.11*detail,.0,1.);
        vec3 shade=mix(vec3(.56,.48,.68),vec3(1.,.80,.76),light);
        shade=mix(shade,vec3(1.,.94,.90),smoothstep(.55,1.,light));
        shade+=.075*(1.-density)*vec3(1.,.8,.67);
        shade=mix(shade,vec3(.82,.79,.88),.68*smoothstep(39.,48.,p.z));
        float opacity=1.-exp(-.42*density*ds);
        sum+=through*opacity*shade;
        through*=1.-opacity;
    }
    fragColor=vec4(sum,1.-through);
}

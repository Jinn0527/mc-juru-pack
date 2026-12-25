#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D Sampler0;
layout(location=0) in vec2 texCoord0;
layout(location=1) in vec4 vertexColor;
layout(location=0) out vec4 fragColor;

float box(vec2 p, vec2 extent, float r) {
    vec2 q=abs(p)-extent+r;
    return length(max(q,0.))+min(max(q.x,q.y),0.)-r;
}
float line(vec2 p,vec2 a,vec2 b) {
    vec2 ab=b-a;
    return length(p-a-ab*clamp(dot(p-a,ab)/dot(ab,ab),0.,1.));
}
float star(vec2 p,float r) {
    vec2 v=abs(p)/r;
    return 1.-smoothstep(.91,1.1,sqrt(v.x*1.3)+sqrt(v.y));
}
float glyph(int k,vec2 p) {
    if(k==1)return box(vec2(abs(p.x)-3.6,p.y),vec2(2.25,7.),1.25);
    if(k==10)return max(-p.x-5.,(p.x-7.)*.51+abs(p.y)*.86)-.8;
    if(k==11){
        if(p.y<0.)p=-p;
        p.y-=4.;
        return min(abs(length(p-vec2(3.,0.))-2.4),max(abs(p.y),max(abs(p.x)-7.,2.5-abs(p.x-3.))))-.9;
    }
    if(k==12)return min(abs(length(p)-7.),min(abs(p.y),abs(length(p*vec2(2.2,1.))-7.)*.6))-.77;
    if(k==13){
        p.x=abs(p.x);
        float cup=min(line(p,vec2(4.5,-6.),vec2(4.5,-2.)),line(p,vec2(0.,-6.),vec2(4.5,-6.)));
        cup=min(cup,abs(length(vec2(p.x,max(p.y+2.,0.)))-4.5));
        float ear=abs(length(vec2(p.x-4.5,max(p.y+4.,0.)))-3.);
        if(p.x>=4.5 && p.y>=-4.8)cup=min(cup,ear);
        cup=min(cup,line(p,vec2(4.5,-4.5),vec2(7.5,-4.5)));
        return min(cup,min(line(p,vec2(0.,2.),vec2(0.,6.)),line(p,vec2(0.,6.),vec2(3.5,6.))))-.85;
    }
    if(k==14)return min(box(p-vec2(-5.,3.),vec2(1.5,3.5),.8),
        min(box(p-vec2(0.,0.),vec2(1.5,6.5),.8),box(p-vec2(5.,1.5),vec2(1.5,5.),.8)));
    p.y=abs(p.y);
    float door=min(line(p,vec2(-6.,0.),vec2(-6.,7.)),line(p,vec2(-6.,7.),vec2(0.,7.)));
    return min(door,min(line(p,vec2(-1.,0.),vec2(7.,0.)),line(p,vec2(7.,0.),vec2(3.5,3.5))))-1.;
}
void main(){
    int k=int(round(vertexColor.r*255.));
    int state=int(round(vertexColor.g*255.));
    vec2 uv=texCoord0;
    vec2 delta=max(fwidth(uv),vec2(.00001));
    float height=round(vertexColor.b*255.);
    float aa=height*delta.y*.7;
    vec2 size=height*vec2(delta.y/delta.x,1.);
    vec2 p=(uv-.5)*size;
    vec3 gold=vec3(1.,.82,.54);
    if(k==1||k>=10){
        vec3 ink=k==1?gold:k==10?vec3(.22,.15,.21):k==15?vec3(1.,.69,.72):vec3(.82,.87,1.);
        float d=glyph(k,(uv-.5)*18.);
        fragColor=vec4(ink,(state==3?.5:1.)*(1.-smoothstep(-aa,aa,d)));
        return;
    }
    float radius=k==0?16.:k==2?13.:k==5?6.:min(11.,height*.32);
    float d=box(p,size*.5,radius);
    float alpha=1.-smoothstep(-aa,aa,d+.25);
    float shine=pow(1.-uv.x,3.)*(1.-uv.y)+uv.x*uv.y*.35;
    float rim=1.-smoothstep(-aa,aa,-d-(state==2?1.85:.7));
    if(k==0){
        // A cool wash over the local world and a pool of light under the player.
        vec2 v=uv-vec2(.48,.52);
        float aurora=exp(-dot(v,v)*6.);
        vec3 hue=mix(vec3(.28,.67,.93),vec3(.73,.48,.95),uv.x*.63+uv.y*.37);
        vec3 rgb=mix(vec3(.085,.09,.18),hue,.14+.64*aurora+.13*shine);
        vec2 pad=vec2(p.x,(p.y-size.y*.5+53.)*6.);
        float platform=length(pad)/size.x;
        rgb+=vec3(.28,.34,.45)*exp(-platform*platform*13.);
        rgb+=vec3(.35,.42,.53)*(1.-smoothstep(.0,.012,abs(platform-.32)));
        float glints=star((uv-vec2(.19,.3))*size,5.)+star((uv-vec2(.29,.22))*size,2.5)
            +star((uv-vec2(.82,.52))*size,4.)+star((uv-vec2(.73,.16))*size,5.5)
            +star((uv-vec2(.83,.21))*size,2.)+star((uv-vec2(.12,.65))*size,2.7);
        rgb+=glints*vec3(1.,.94,.81);
        fragColor=vec4(rgb+rim*(.17+.5*shine),alpha*min(1.,.69+.21*aurora+glints));
        return;
    }
    float hot=state==1||state==2?1.:0.;
    vec3 rgb=vec3(.78,.83,.99);
    float opacity=.108+shine*.11+hot*.15;
    if(k==2){
        rgb=mix(vec3(1.,.89,.66),vec3(1.,.70,.43),uv.x*.75+uv.y*.25);
        rgb=mix(rgb,vec3(1.),.22*hot+.24*shine);
        opacity=.98;
    }
    if(k==4){rgb=vec3(1.,.48,.56);opacity=.115+hot*.18;}
    if(k==5){rgb=vec3(.23,.12,.19); opacity=.09; rim*=.4;}
    if(state==3)opacity=.06;
    float border=state==2?1.:.22+.56*shine+.28*hot;
    fragColor=vec4(mix(rgb,vec3(1.),rim*border),alpha*min(1.,opacity+rim*border));
}

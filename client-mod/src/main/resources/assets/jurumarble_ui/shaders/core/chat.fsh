#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D Sampler0;
layout(location=0) in vec2 texCoord0;
layout(location=1) in vec4 vertexColor;
layout(location=0) out vec4 fragColor;

float rounded(vec2 q, float r) {
    return length(max(q,0.0)) + min(max(q.x,q.y),0.0) - r;
}
void main() {
    int kind=int(round(vertexColor.r*255.0));
    vec2 size=1.0/max(fwidth(texCoord0),vec2(0.00001));
    vec2 uv=0.5+0.5*texCoord0;
    vec2 pos=texCoord0*size;
    float a=vertexColor.a;
    if (kind==4) {
        vec2 p=texCoord0*10.0;
        float bubble=rounded(abs(p-vec2(0,-1))-vec2(4.5,3.5),3.5);
        float tail=max(max(-p.x-8.0,p.x+p.y-1.0),6.0-p.y);
        float cut=max(max(-p.x-6.4,p.x+p.y+1.0),4.0-p.y);
        float stroke=max(min(bubble,tail),-min(bubble+1.6,cut));
        float dotdist=length(vec2(p.x-clamp(round(p.x/3.8),-1.0,1.0)*3.8,p.y+1.0))-0.94;
        fragColor=vec4(0.96,0.96,1.0,a*(1.0-smoothstep(-0.45,0.45,min(stroke,dotdist))));
        return;
    }
    float r=min(size.x,size.y);
    if (kind==0 || kind==5) r=min(r,size.x*0.136);
    if (kind==6) r=min(r,size.x*0.048);
    if (kind==7) r=min(r,size.x*0.155);
    // Avoid changing corner radius within a 3:1 lens due to derivative noise.
    if (kind>=10) r*=size.x>size.y*2.98 ? 0.94 : (kind==21 ? 0.115 : 0.40);
    if (kind==3) r*=0.66;
    vec2 q=abs(pos)-size+r;
    float d=rounded(q,r);
    float alpha=1.0-smoothstep(-1.15,0.1,d);
    float rim=smoothstep(-2.1,-0.65,d);
    float glint=pow(max(0.0,1.0-uv.x*0.50-uv.y*0.63),3.0)
               + 0.62*pow(max(0.0,uv.x*0.64+uv.y*0.59-0.23),4.0);
    if (kind==3) {
        vec2 pixel=floor(uv*8.0)+vec2(8.5);
        vec2 atlas=vec2(64.0,textureSize(Sampler0,0).y==32 ? 32.0 : 64.0);
        vec4 skin=texture(Sampler0,pixel/atlas);
        vec4 hair=texture(Sampler0,(pixel+vec2(32,0))/atlas);
        fragColor=vec4(mix(mix(skin.rgb,hair.rgb,hair.a),vec3(1),0.25*rim),alpha*a);
        return;
    }
    if (kind==1) {
        float shine=0.065+0.068*(1.0-uv.x);
        fragColor=vec4(0.94,0.94,1.0,a*alpha*(shine+rim*(0.22+0.35*glint)));
        return;
    }
    // Local tinted lenses above the shared world sample. No extra scene reads.
    if (kind>=10) {
        const vec4 tints[12]=vec4[12](
            vec4(0.85,0.87,1.0,0.075),vec4(0.85,0.88,1.0,0.115),
            vec4(0.35,0.75,1.0,0.205),vec4(0.35,1.0,0.83,0.19),
            vec4(1.0,0.73,0.33,0.215),vec4(1.0,0.53,0.64,0.20),
            vec4(1.0,0.69,0.33,0.30),vec4(0.28,0.97,0.83,0.27),
            vec4(1.0,0.78,0.49,0.95),vec4(0.90,0.92,1.0,0.33),
            vec4(0.68,0.56,1.0,0.20),vec4(0.09,0.08,0.18,0.41));
        vec4 tint=tints[kind-10];
        float light=0.52*glint+0.18*(1.0-uv.y);
        float edge=rim*(kind>=16 && kind<=19 ? 0.78 : 0.24+light);
        vec3 col=mix(tint.rgb,vec3(1.0),light*0.22+edge*0.33);
        fragColor=vec4(col,a*alpha*min(1.0,tint.a+light*0.11+edge));
        return;
    }
    vec3 base=vec3(0.046,0.049,0.058);
    float bevel=exp(min(d,0.0)*0.21);
    if (kind==0 || kind==6 || kind==7) {
        // Derive the bevel and blur radius from the full-resolution quad.
        vec2 stepSize=0.5/size;
        vec2 normal=sign(pos)*max(q,vec2(0.0))/max(r,1.0);
        vec2 center=vec2(uv.x,1.0-uv.y)-normal*vec2(1,-1)*bevel*stepSize*4.0;
        vec2 t=stepSize*min(3.5,size.x*0.02);
        // Four bilinear samples of the reduced scene; text and edges stay at native resolution.
        vec2 a1=vec2(0.72,0.30)*t, a2=vec2(-0.30,0.72)*t;
        vec3 blur=0.25*(texture(Sampler0,center+a1).rgb+texture(Sampler0,center-a1).rgb
                      +texture(Sampler0,center+a2).rgb+texture(Sampler0,center-a2).rgb);
        base+=blur*((kind==6 ? 0.30 : 0.39)+0.06*bevel);
    }
    base+=0.038*glint+0.026*bevel;
    fragColor=vec4(mix(base,vec3(0.96,0.965,1.0),rim*(0.24+0.77*glint)),a*alpha*(kind==5 ? 0.56 : 0.90));
}

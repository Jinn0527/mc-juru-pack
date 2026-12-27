#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>
uniform sampler2D TexA;
layout(location=0) in vec2 texCoord;
layout(location=0) out vec4 fragColor;

// One exposure. Sample along the projected camera trajectory only within
// a shot. Never blend consecutive frames, subtitles, portraits or cuts.
vec2 shutter(vec2 uv,bool lake){
    vec2 p=uv-.5;
    float t=T.x;
    if(lake){
        float speed=ease(11.7,13.2,t)*(1.-ease(16.7,18.3,t));
        return speed*vec2(p.x,p.y+.074)*.048*ease(.018,.32,-p.y);
    }
    float bank=ease(.92,3.42,t)*(1.-ease(3.74,4.44,t));
    float side=ease(4.46,5.05,t)*(1.-ease(6.94,7.56,t));
    float climb=ease(10.39,11.27,t)*(1.-ease(13.25,13.84,t));
    float run=ease(14.,15.8,t)*(1.-ease(18.38,19.56,t));
    float edge=ease(.12,.41,length(p*vec2(1.,1.24)));
    return edge*((bank+run)*.036*p+side*vec2(.014,0.)+climb*vec2(-.009,-.004));
}

void main(){
    bool lake=S.x>.5;
    vec4 src=texture(TexA,texCoord);
    if(lake && src.a>.5){fragColor=vec4(src.rgb,1.);return;}
    vec2 velocity=shutter(texCoord,lake)*clamp(S.w,0.,1.);
    vec3 light=src.rgb;
    if(length(velocity)>.0006){
        vec3 sum=2.*light;
        for(int i=1;i<=3;i++){
            vec2 d=velocity*(float(i)/6.);
            vec4 a=textureLod(TexA,texCoord-d,0.), b=textureLod(TexA,texCoord+d,0.);
            sum+=lake && a.a>.5?light:a.rgb;
            sum+=lake && b.a>.5?light:b.rgb;
        }
        light=sum*.125;
    }
    // Leave blacks untouched. Only spread radiance above diffuse white.
    vec2 pixel=vec2(1./T.z,1.)*.0048;
    vec3 glow=vec3(0.);
    for(int i=0;i<6;i++){
        float a=float(i)*PI/3.;
        vec3 tap=textureLod(TexA,texCoord+pixel*vec2(cos(a),sin(a)),0.).rgb;
        glow+=clamp(tap-1.,0.,5.);
    }
    light+=glow*.013;
    vec3 c;
    if(lake){
        vec3 film=grade(light);
        float peak=max(max(light.r,light.g),light.b);
        c=mix(film,film*(.83+.17*light/max(.01,peak)),.65*ease(1.,4.,peak));
    }else{
        vec3 over=max(vec3(0.),light-.76);
        c=min(light,.76)+over/(1.+over/.24);
    }
    fragColor=vec4(c+(hash21(gl_FragCoord.xy+3.)-.5)/255.,1.);
}

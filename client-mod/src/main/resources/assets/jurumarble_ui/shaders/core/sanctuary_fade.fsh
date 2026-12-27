#version 330
#extension GL_ARB_separate_shader_objects : require
#include <jurumarble_ui:cine.glsl>
uniform sampler2D TexA;
layout(location=0) in vec2 texCoord;
layout(location=0) out vec4 fragColor;

void main(){
    float visibility=1.-smoothstep(496.,516.,S.x)+smoothstep(524.,545.,S.x);
    vec3 color=texture(TexA,texCoord).rgb;
    vec2 uv=texCoord*2.-1.;
    vec4 old=Inv*vec4(uv,.5,1.);
    vec2 stepUV=old.w>.01?(old.xy/old.w-uv)*.5:vec2(0.);
    float motion=length(stepUV);
    float mask=smoothstep(.06,.89,length(uv))*(1.-smoothstep(.10,.27,motion));
    stepUV*=S.y*S.w*mask;
    stepUV*=min(1.,.012/max(.00001,length(stepUV)));
    if(length(stepUV)>.0008){
        vec3 c=color*2.;
        for(int i=1;i<=3;i++)c+=textureLod(TexA,texCoord+stepUV*float(i)/3.,0.).rgb;
        color=c*.2;
    }
    // Gentle shoulder on the world pass. This input has already passed
    // through the player's shader pack. Do not raise the black floor.
    float hit=exp(-abs(S.x-300.)*.084),top=exp(-abs(S.x-460.)*.059);
    vec2 d=vec2(1./T.z,1.)*.0052;
    vec3 bloom=vec3(0.);
    for(int j=0;j<6;j++){
        float a=float(j)*PI/3.;
        vec3 tap=textureLod(TexA,texCoord+d*vec2(cos(a),sin(a)),0.).rgb;
        bloom+=max(tap-.69,0.);
    }
    color+=bloom*(.049+.095*hit+.077*top);
    color*=vec3(1.06,1.037,1.022)+vec3(.31,.20,.094)*(hit+.62*top);
    vec3 bright=max(color-.83,0.);
    color=min(color,.83)+bright/(1.+bright/.235);
    fragColor=vec4(color*visibility,1.);
}

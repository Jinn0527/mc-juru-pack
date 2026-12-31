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

uniform sampler2D TexC;
void main(){
    vec3 world=textureLod(TexA,texCoord,0.).rgb;
    vec4 cloud=textureLod(TexC,texCoord,0.);
    float z=surfaceDistance(texCoord);
    // Preserve the full resolution silhouettes of the station, rails and passengers.
    vec3 ray=normalize(placeAt(texCoord,.01));
    float edge=ray.y>0.?mix(18.,-100.,Boom.w):18.;
    if(max(Cam.z,Cam.z+ray.z*z)<edge)cloud=vec4(0.);
    else if(z<5.)cloud*=smoothstep(.0,5.,z);
    fragColor=vec4(world*(1.-cloud.a)+cloud.rgb,1.);
}

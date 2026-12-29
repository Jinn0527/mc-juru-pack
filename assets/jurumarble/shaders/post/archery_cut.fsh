#version 330
#extension GL_ARB_separate_shader_objects : require

// In the archer's breath: ivory / cold air / gold. Keep the shaft visible even at peak impact.
uniform sampler2D InSampler;
uniform sampler2D MarkSampler;
layout(location = 0) in vec2 texCoord;
layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 MarkSize;
};
layout(std140) uniform ArcheryCut {
    vec4 Clock;   // frame, loose, speed ramp, contact
    vec4 Style;   // end, X, reserved
};
layout(location = 0) out vec4 fragColor;

float bell(float n) { return exp(-n*n); }
float luma(vec3 c) { return dot(c, vec3(0.2126,0.7152,0.0722)); }

void main() {
    float i = Clock.x;
    float pull = i - Clock.y;
    float age = i - Clock.w;
    float x = Style.y;
    float k = smoothstep(0.,10.,i) * smoothstep(0.,14., Style.x-i-1.);
    float aspect = OutSize.x / OutSize.y;
    vec2 shape = vec2(aspect,1.);
    vec2 p = (texCoord-.5) * shape;
    float r = length(p);
    float bars = k * mix(.056,.102,x);
    if (abs(p.y) > .5-bars) { fragColor = vec4(0.,0.,0.,1.); return; }

    float time = max(0.,age);
    float strike = step(0.,age);
    float energy = mix(.54,1.,x) * strike;
    float draw = smoothstep(32.,71.,i) * x * (1.-step(0.,pull));
    float speed = smoothstep(-1.,1.,pull) * (1.-smoothstep(Clock.z-3.,Clock.z+4.,i));
    float hold = x * smoothstep(Clock.z+4., Clock.w-15.,i) * (1.-strike);
    float cold = x * smoothstep(0.,20.,i) * (1.-smoothstep(-1.,4.,age));
    // Recoil is directional. No continuous camera vibration.
    vec2 shock = vec2(.0055,-.008) * sin(time*1.83) * energy * exp(-time*.50);
    float radius = .045 + .061*time;
    float ring = bell((r-radius)/(.015+time*.0025)) * energy * (1.-smoothstep(6.,17.,time));
    vec2 ray = p / max(r,.001);
    vec2 uv = .5 + (texCoord-.5) * (1. - k*.022 - draw*.38 - hold*.055
        - energy*.060*exp(-time*.32)) + (shock-ray*ring*.012)/shape;
    vec3 c = texture(InSampler,uv).rgb;
    // Five taps, confined to fast travel / ring. Never smear the point of contact.
    float streak = (.084*speed + .028*ring) * smoothstep(.08,.55,r);
    if (streak > .001) {
        vec2 d = (uv-.5)*streak*.25;
        c = (c*3. + texture(InSampler,uv-d).rgb*2. + texture(InSampler,uv-2.*d).rgb*1.6
            + texture(InSampler,uv-3.*d).rgb + texture(InSampler,uv-4.*d).rgb*.7)/8.3;
    }
    // Shallow depth of field on the face and a rack to the arrowhead in the held shot.
    float focus = (1.-smoothstep(29.,32.,i))*x*k + hold;
    float blur = focus*smoothstep(.19,.70,r);
    if (blur > .01) {
        vec2 d = vec2(.004,.002)*blur/shape;
        vec2 e = vec2(-.002,.004)*blur/shape;
        c = (c*1.4 + texture(InSampler,uv-d).rgb + texture(InSampler,uv+d).rgb
            + texture(InSampler,uv-e).rgb + texture(InSampler,uv+e).rgb)/5.4;
    }
    float lum = luma(c);
    vec3 shadows = vec3(.012,.025,.052)*(1.-lum);
    vec3 film = (c-.4)*1.09+.396 + shadows;
    film = mix(film,vec3(lum),.38*cold+.29*hold);
    film *= mix(vec3(1.04,1.00,.96),vec3(.79,.96,1.10),cold);
    // Subtle light rolloff and peripheral falloff, stronger during the last held breath.
    float v = smoothstep(.2,1.,r);
    film *= 1.-v*(.35+.30*draw+.43*hold);
    c = mix(c,film,k);
    vec3 tint = mix(vec3(.57,.87,1.),vec3(1.,.69,.28),x);
    float gate = smoothstep(.043,.135,r);
    if (speed > .01) {
        float a = atan(p.y,p.x+.00001);
        float tracer = pow(.5+.5*sin(69.*a+5.*sin(13.*a)),16.);
        c += vec3(.74,.9,1.) * tracer * speed * smoothstep(.26,.83,r)
            * (.09+.14*bell(sin(a*6.+i*.46-r*3.)*2.));
    }
    // Let the light catch only the silver point as time slows. The crest crosses the shaft once.
    if (hold > .01) {
        float sweep = smoothstep(-36.,-9.,age);
        float edge = bell((p.x-mix(-.54,.105,sweep))/.053);
        c += vec3(.55,.78,1.) * smoothstep(.40,.83,lum) * edge * bell(p.y/.094) * hold * .75;
    }
    if (energy > 0. && age < 42.) {
        float glint = exp(-abs(p.y)*94.-abs(p.x)*2.)*exp(-time*.17);
        float secondary = bell((r-radius*.68)/.009) * x * exp(-time*.15);
        float aura = exp(-time*.082) * bell((r-.24)*3.4);
        // Light starts outside the X ring and rolls across the target face.
        c += tint * gate * (ring*.51 + energy*(.19*secondary+.85*glint+.17*aura));
        c += tint * max(lum-.68,0.) * .26 * aura * energy;
    }

    // Typeset in normalized picture space, independent of the player's HUD scale.
    float reveal = age - mix(8.,15.,x);
    float opacity = smoothstep(0.,8.,reveal) * smoothstep(4.,18.,Style.x-i);
    if (opacity > 0.) {
        float width = min(aspect*.78,mix(.61,.79,x));
        vec2 pos = vec2(p.x, -p.y-.255-.017*(1.-opacity));
        vec2 st = pos / (width * vec2(1.,MarkSize.y/MarkSize.x)) + .5;
        float veil = bell(pos.y/.102) * bell(p.x/(width*.65));
        c *= 1. - .72*veil*opacity;
        if (min(st.x,st.y) > 0. && max(st.x,st.y) < 1.) {
            vec4 ink = texture(MarkSampler,st);
            float shine = bell((st.x-((reveal-4.)/20.))/.11);
            c = mix(c,ink.rgb + .28 * shine * tint,ink.a * opacity);
        }
    }
    fragColor = vec4(clamp(c,0.,1.),1.);
}

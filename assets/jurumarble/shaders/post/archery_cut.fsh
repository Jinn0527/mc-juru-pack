#version 330
#extension GL_ARB_separate_shader_objects : require

// In the archer's breath: ivory / cold air / gold. Keep the shaft visible even at peak impact.
uniform sampler2D InSampler;
uniform sampler2D MarkSampler;
uniform sampler2D FlareSampler;
layout(location = 0) in vec2 texCoord;
layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 MarkSize;
    vec2 FlareSize;
};
layout(std140) uniform ArcheryCut {
    vec4 Clock;   // frame, loose, speed ramp, contact
    vec4 Style;   // end, X, reserved
};
layout(location = 0) out vec4 fragColor;

float bell(float n) { return exp(-n*n); }
float luma(vec3 c) { return dot(c, vec3(0.2126,0.7152,0.0722)); }

// Frames are consecutive channels in an 8x6 atlas. Guard the bilinear footprint.
float plate(vec2 p, int frame) {
    int tile = frame/3;
    vec2 grid = vec2(8.,6.);
    vec2 cell = vec2(float(tile%8),float(tile/8));
    vec2 uv = vec2(.5+p.x*.5,.5-p.y);
    vec2 pad = grid / FlareSize;
    vec3 mask = texture(FlareSampler,(cell+clamp(uv,pad,1.-pad))/grid).rgb;
    return mask[frame%3]*(1.-smoothstep(.94,1.,max(abs(p.x),abs(2.*p.y))));
}

vec3 fire(float a, vec3 hue) {
    return a*(hue*1.14+vec3(.76,.81,.84)*smoothstep(.39,1.16,a));
}

float star(vec2 p, float scale) {
    vec2 q = abs(p)/scale;
    return exp(-q.x*5.-q.y*290.) + .54*exp(-q.x*185.-q.y*36.) + .6*exp(-length(q)*39.);
}

// The hot moving ends leave an incandescent spine, wisps and a much broader halo.
float cut(vec2 p, vec2 dir, float t) {
    if (t < 0. || t > 34.) return 0.;
    float u = abs(dot(p,dir));
    float v = dot(p,vec2(-dir.y,dir.x));
    float tip = .070+.88*(1.-exp(-t*.172));
    float envelope = (1.-smoothstep(tip-.02,tip+.06,u))*(1.-smoothstep(6.,34.,t));
    float width = .0018+.007*exp(-t*.115);
    float fringe = .006+.042*u + .009*sin(15.*u-t*.36);
    float wisps = bell((abs(v)-fringe)*420.) * (.32+.24*cos(20.*u-t*.63));
    float spine = 1.46*bell(v/width) + .61*exp(-abs(v)*57.) + .25*bell(v*12.);
    return envelope * (spine+wisps) * (1.-smoothstep(.42,.92,u))
           + star(vec2(u-tip,v),.96)*(1.-smoothstep(5.,13.,t));
}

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
    float energy = mix(.82,1.,x) * strike;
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
    vec3 tint = mix(vec3(.075,.59,1.),vec3(1.,.41,.046),x);
    vec3 white = mix(vec3(.82,1.,1.),vec3(1.,.97,.74),x);
    vec3 light = vec3(0.);
    vec2 geom = (uv-.5)*shape;
    // On the shoulder take the sparks contract into the sight. Cut clean on release.
    if (draw > .0) {
        float wind = (1.-draw)*.46;
        mat2 twist = mat2(cos(wind),sin(wind),-sin(wind),cos(wind));
        float dust = plate((twist*p)*(.72+draw*.16),96+int(2.+(1.-draw)*21.));
        c *= 1.-draw*.32;
        light += fire(dust*1.24, tint)*smoothstep(.0,.45,draw);
        light += (white*.62+tint)*star(p, .75+draw*.4)*draw*draw;
    }
    if (speed > .01) {
        float a = atan(p.y,p.x+.00001);
        float tracer = pow(max(.5+.5*sin(69.*a+5.*sin(13.*a)),0.),16.);
        float beam = smoothstep(.21,.79,r)*(.16+.71*bell(sin(a*6.+i*.46-r*3.)*2.));
        light += mix(tint,white,.35)*tracer*speed*beam;
        float ignition = bell((r-.12-.101*pull)/.023);
        light += tint*ignition*.65*speed + tint*speed*beam*.17;
    }
    // Sample in scene space so the optical push-in also moves the helix.
    if (age < 0. && i >= mix(Clock.z,Clock.y,x)) {
        int frame = x>.5 ? int(pull) : 79+int(i-Clock.z);
        float threads = plate(geom,frame);
        float load = smoothstep(-14.,-.5,age);
        c *= 1.-.23*hold-.14*load;
        light += fire(threads*1.26,tint);
        // Point moves from the orbit pivot to the bull. Its specular travels down the shaft.
        float edge = bell((p.x-mix(-.59,.104,smoothstep(-36.,-7.,age)))/.047);
        light += white * smoothstep(.40,.83,lum) * edge * bell(p.y/.094) * hold * .86;
        light += tint * bell((p.y-.001)*11.) * bell((p.x+.14)*2.) * (.09+load*.14);
    }
    if (strike > 0. && age < 48.) {
        // Delay the second stroke by 100 ms. The score opens up as the trails recede.
        vec2 hit = p-vec2(0.,.054*smoothstep(0.,24.,age));
        float d = length(hit);
        float clear = mix(1.,smoothstep(.025,.091,d),smoothstep(1.,6.,age));
        float tail = 1.-smoothstep(12.,44.,age);
        c *= 1. - (.24+.38*smoothstep(.10,.50,d))*tail;
        float sparks = plate(hit,96+int(age));
        float rays = 0.;
        if (x>.5) {
            rays = cut(hit,vec2(.800,.600),age) + cut(hit,vec2(.800,-.600),age-2.);
        } else {
            rays = cut(hit,vec2(.961,.276),age*1.54);
        }
        float echo = bell((d-radius*.62)/.005) * exp(-age*.13);
        float flare = exp(-age*.29)*star(hit,2.9);
        float blast = bell(d*4.)*exp(-age*.27);
        float rim = ring*(.68+.32*cos(35.*d-age*1.3));
        light += (fire(rays,tint) + fire(sparks*1.42,tint) +
            (white*.48+tint)*flare + tint*(blast*.98+rim*.91+echo*.75))*clear;
    }
    c += light;
    // Typeset in normalized picture space, independent of the player's HUD scale.
    float reveal = age - mix(8.,15.,x);
    float opacity = smoothstep(0.,8.,reveal) * smoothstep(4.,18.,Style.x-i);
    if (opacity > 0.) {
        float width = min(aspect*.78,mix(.61,.79,x));
        vec2 pos = vec2(p.x, -p.y-.255-.017*(1.-opacity));
        vec2 st = pos / (width * vec2(1.,MarkSize.y/MarkSize.x)) + .5;
        float veil = bell(pos.y/.102) * bell(p.x/(width*.65));
        c *= 1. - .72*veil*opacity;
        vec2 glint = vec2(abs(p.x)-width*(.24+.18*smoothstep(0.,18.,reveal)),pos.y);
        float rayGlow = .17+.6*bell((reveal-10.)/7.);
        c += (tint + white*.21) * star(glint,.65)*opacity*rayGlow;
        if (min(st.x,st.y) > 0. && max(st.x,st.y) < 1.) {
            vec4 ink = texture(MarkSampler,st);
            float shine = bell((st.x-((reveal-4.)/20.))/.11);
            c = mix(c,ink.rgb + .28 * shine * tint,ink.a * opacity);
        }
    }
    fragColor = vec4(clamp(c,0.,1.),1.);
}

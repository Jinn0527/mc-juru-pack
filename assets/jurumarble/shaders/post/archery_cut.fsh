#version 330
#extension GL_ARB_separate_shader_objects : require

// In the archer's breath: ivory / cold air / gold. Keep the shaft visible even at peak impact.
uniform sampler2D InSampler;
uniform sampler2D MarkSampler;
uniform sampler2D FlareSampler;
uniform sampler2D FractureSampler;
layout(location = 0) in vec2 texCoord;
layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 MarkSize;
    vec2 FlareSize;
    vec2 FractureSize;
};
layout(std140) uniform ArcheryCut {
    vec4 Clock;   // frame, loose, speed ramp, contact
    vec4 Style;   // end, X, reverse angle, glass contact
};
layout(location = 0) out vec4 fragColor;

float bell(float n) { return exp(-n*n); }
float luma(vec3 c) { return dot(c, vec3(0.2126,0.7152,0.0722)); }

// Frames are consecutive channels in an 8x6 atlas. Guard the bilinear footprint.
float plate(vec2 p, int frame) {
    int tile = frame < 144 ? frame/3 : frame-144;
    vec2 grid = vec2(8.,6.);
    vec2 cell = vec2(float(tile%8),float(tile/8));
    vec2 uv = vec2(.5+p.x*.5,.5-p.y);
    vec2 pad = grid / FlareSize;
    vec4 mask = texture(FlareSampler,(cell+clamp(uv,pad,1.-pad))/grid);
    return mask[frame<144 ? frame%3 : 3]*(1.-smoothstep(.94,1.,max(abs(p.x),abs(2.*p.y))));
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

// Perspective intersections for the inbound arrow, up to the flash at contact.
void facet(vec3 ray, vec3 a, vec3 b, vec3 c, vec3 steel, inout vec4 surface) {
    vec3 e = b-a, f = c-a;
    vec3 h = cross(ray,f);
    float det = dot(e,h);
    if (abs(det)<1e-8) return;
    vec3 v = cross(-a,e);
    vec3 hit = vec3(dot(-a,h),dot(ray,v),dot(f,v))/det;
    if (min(hit.x,hit.y)<0. || hit.x+hit.y>1. || hit.z<.05 || hit.z>=surface.w) return;
    vec3 normal = normalize(cross(e,f));
    if (dot(normal,ray)>0.) normal=-normal;
    vec3 refl = reflect(normalize(ray),normal);
    float sky = smoothstep(-.4,.45,refl.y);
    float sheen = bell((refl.y-.35)*8.);
    float edge = min(min(hit.x,hit.y),1.-hit.x-hit.y);
    // A narrow machined bevel catches the sky as the arrow spins.
    float grind = .5+.5*sin((hit.z*2.+dot(ray,vec3(.031,.018,0.)))*560.);
    float shine = .5+.5*sin(54.*hit.z+normal.x*3.);
    vec3 color = steel*(.52+.45*sky+.079*grind+.25*shine)+vec3(.33,.39,.48)*sheen;
    color *= .79+.21*smoothstep(0.,.30,hit.x);
    color += .13*(1.-smoothstep(.0,.026,edge));
    surface = vec4(color,hit.z);
}

vec3 broadhead(vec3 c, vec2 p, float t) {
    float lead = clamp(-t/36.,0.,1.);
    float depth = .295 + 20.*pow(lead,2.55);
    if (length(p) > .38/depth*.295) return c;
    const float tilt = .28;
    float spin = .44 - 2.5*lead;
    vec3 side = vec3(cos(spin),-sin(spin),0.);
    vec3 up = vec3(sin(spin),cos(spin),0.);
    vec3 forward = up*sin(tilt) - vec3(0.,0.,cos(tilt));
    vec3 ridge = up*cos(tilt) + vec3(0.,0.,sin(tilt));
    vec3 tip = vec3(0.,0.,depth);
    vec3 axis = tip - forward*.160;
    vec3 ray = vec3(p/.714,1.);
    vec4 surf = vec4(0.,0.,0.,1e4);
    // The gold socket, rear corners and two halves of the hollow-ground blade.
    vec3 heel = axis - .047*forward;
    vec3 spine = axis - ridge*.031 + forward*.039;
    vec3 notch = axis - .027*forward - .014*ridge;
    for(int j=0;j<2;j++) {
        float s = j==0 ? -1. : 1.;
        vec3 spur = axis+side*.084*s - forward*.106;
        vec3 edge = axis+side*.055*s - forward*.043 - .008*ridge;
        vec3 root = axis+side*.024*s + forward*.025 - .010*ridge;
        vec3 shoulder = heel+side*.024*s;
        vec3 pin = heel-.015*ridge;
        vec3 gold = j==0 ? vec3(.99,.69,.29) : vec3(.51,.24,.055);
        facet(ray,notch,shoulder,pin,gold,surf);
        facet(ray,notch,root,shoulder,gold*.7,surf);
        vec3 bevel = j==0 ? vec3(.94,1.,1.) : vec3(.63,.80,.91);
        vec3 face = j==0 ? vec3(.49,.64,.84) : vec3(.15,.27,.43);
        facet(ray,tip,spur,edge,bevel,surf);
        facet(ray,tip,edge,spine,face,surf);
        facet(ray,edge,spine,root,face*.65,surf);
        facet(ray,root,notch,spine,vec3(.12,.17,.28),surf);
        facet(ray,spur,edge,root,face*.66,surf);
        // Stepped central rib.
        vec3 lip = spine+.008*s*side-.003*ridge;
        facet(ray,tip,lip,spine,gold*1.38,surf);
        facet(ray,spine,lip,notch,face,surf);
    }
    // Shaft and gold bindings recede on the same axis as the visible blade.
    if (surf.w > 1e3) {
        vec2 a = .714*heel.xy/heel.z;
        vec3 nock = heel-forward*.70;
        vec2 span = .714*nock.xy/nock.z-a;
        float along = clamp(dot(p-a,span)/max(dot(span,span),1e-9),0.,1.);
        float across = length(p-a-span*along)*mix(heel.z,nock.z,along);
        if (across<.010) {
            vec3 wrap = along<.20 || along>.91 ? vec3(1.,.65,.19) : vec3(.14,.18,.26);
            c = wrap*(1.-.56*across/.010);
        }
    }
    if (surf.w < 1e3) c = surf.rgb;
    c += vec3(.93,.73,.34)*exp(-length(p)*24.)*.12;
    c += vec3(1.,.88,.60)*star(p,.53)*.19;
    return c;
}

// Only the glass and its refracted background remain after contact.
vec3 brokenLens(vec2 p, vec2 shape, float t) {
    float r = length(p);
    float settle = smoothstep(1.,9.,t);
    float kick = exp(-t*.208);
    float roll = .027*sin(1.72*t)*kick;
    mat2 bank = mat2(cos(roll),sin(roll),-sin(roll),cos(roll));
    vec2 lens = p;
    vec2 uv = vec2(.5+.5*lens.x,.5-lens.y);
    vec2 guard = 1./FractureSize;
    vec3 crack = texture(FractureSampler,clamp(uv,guard,1.-guard)).rgb;
    float reach = length(lens);
    float front = .054 + t*.14 + t*t*.004;
    float opened = (1.-smoothstep(front-.034,front+.018,reach))
        * (1.-smoothstep(.9,1.,max(abs(lens.x),abs(2.*lens.y))));
    float id = crack.b;
    float phase = 6.283185*id;
    vec2 slope = vec2(sin(phase),cos(phase*3.));
    vec2 offset = slope * (.015+.009*settle) * opened;
    float shake = .032*kick;
    vec2 q = (bank*p) * (.86+.075*settle) + offset + shake*vec2(sin(1.64*t),cos(2.31*t));
    vec2 split = (.002+.004*kick+.006*crack.g)*slope/shape*opened;
    vec2 src = clamp(.5 + q/shape, vec2(.015), vec2(.985));
    vec3 c = vec3(texture(InSampler,src+split).r,texture(InSampler,src).g,texture(InSampler,src-split).b);
    float glint = bell((lens.x + .32*lens.y + .77 - t*.091 + slope.x*.066)*6.);
    float gleam = .5+.5*sin(phase*2.+t*.29);
    c *= 1. - opened*(.13+.32*id+.35*crack.g);
    c += vec3(.23,.52,.83) * opened * (gleam*.19+glint*.28);
    float hold = smoothstep(10.,36.,t);
    c *= (1. - .41*hold) * (.84-.28*smoothstep(.22,.94,r));
    c *= 1.-.59*bell(r*4.2);
    vec3 rim = mix(vec3(.39,.73,1.),vec3(1.,.81,.48),max(0.,1.-reach*3.)+glint*.18);
    float edges = crack.r*(1.08+gleam*.41) + crack.g*(.43+glint*.55);
    float remaining = 1.-.39*hold*max(0.,1.-crack.g);
    c += rim*opened*edges*remaining*(.76+glint+.38*kick);
    if (t < 48.) {
        float chips = plate(p,96+int(t));
        c += fire(1.20*chips,vec3(.39,.72,1.))*remaining;
    }

    c += vec3(.64,.82,1.) * bell((reach-front)*38.)*.48*kick;
    return c;
}

// Alpha shares the fracture map's already allocated RGBA texture. The 6x7 grid
// contains the approach of the sparks. Coordinates are relative to the drawn point.
vec3 charging(vec2 p, float i, float draw, vec3 tint, vec3 white) {
    int frame = int(i)-32;
    vec2 tile = vec2(float(frame%6),float(frame/6));
    vec2 size = vec2(336.,144.);
    vec2 px = vec2(p.x,-p.y)*180.;
    vec2 edge = size*.5-abs(px);
    float inside = smoothstep(1.,12.,edge.x)*smoothstep(1.,4.,edge.y);
    vec2 pixel = tile*size + clamp(px+.5*size, vec2(1.), size-1.);
    float threads = texture(FractureSampler,pixel/FractureSize).a * inside;
    float r = length(p);
    float pulse = .65*bell((i-40.)*.48)+.79*bell((i-54.)*.48)+bell((i-65.)*.48);
    float pinch = smoothstep(63.,71.,i);
    float strength = smoothstep(32.,40.,i);
    float aura = .12 + .43*draw + .30*pulse + .21*pinch;
    // A hot white heart inside a softer corona. Preserve the blade silhouette
    // under the first two pulses, then compress down to the release.
    float core = .008 + .015*draw + .009*pulse - .012*pinch;
    vec3 light = fire(threads*(1.08+.37*draw),mix(tint,vec3(1.,.62,.18),pinch));
    light += (white + tint*.35) * bell(r/core) * (1.+.85*draw);
    light += vec3(1.,.39,.045)*exp(-r*15.)*aura;
    light += vec3(1.,.73,.29)*star(p,.58+draw*.80+.77*pulse)*aura;
    // A foreshortened shock travels inward on every pulse of the soundtrack.
    float time = i<41. ? 40.-i : i<55. ? 54.-i : 65.-i;
    float radius = .025+.004*time*time;
    vec2 q = vec2(.92*p.x+.39*p.y,(-.39*p.x+.92*p.y)*(1.62-.65*draw));
    float dist = (length(q)-radius)/(.002+.014*radius);
    float front = (bell(dist)+.24*bell(dist*.23))*smoothstep(0.,2.,time)*(1.-smoothstep(6.,11.,time));
    light += vec3(1.,.69,.28)*front*(.22+.38*draw);
    // Match the two diagonal strokes of the X at impact.
    if (i>=62.) {
        float stroke = bell((i-68.8)*.34);
        vec2 crossRay = vec2(.6*p.x-.8*p.y, .6*p.x+.8*p.y);
        light += vec3(1.,.68,.31)*(exp(-abs(crossRay.x)*355.)+exp(-abs(crossRay.y)*355.))
               * stroke * exp(-r*4.4);
    }
    return light*strength;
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

    float back = i-Style.z;
    float glass = i-Style.w;
    bool replay = x>.5 && back>=0. && glass<0.;
    bool broken = x>.5 && glass>=0.;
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
    vec2 uv = .5 + (texCoord-.5) * (1. - k*.022 - draw*.13 - hold*.055
        - energy*.060*exp(-time*.32)) + (shock-ray*ring*.012)/shape;
    vec3 c = texture(InSampler,uv).rgb;
    // Five taps, confined to fast travel / ring. Never smear the point of contact.
    float streak = (.084*speed + .028*ring + (replay ? .031+.12*smoothstep(14.,36.,back) : 0.)) * smoothstep(.08,.55,r);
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
    if (x>.5 && i>=32. && pull<0.) {
        c *= 1. - .39*draw;
        light += charging(p,i,draw,tint,white);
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
    if (age < 0. && pull >= 0.) {
        int frame = x>.5 ? int(pull) : (i<Clock.z ? 144+int(pull) : 79+int(i-Clock.z));
        float threads = plate(geom,frame);
        float load = smoothstep(-14.,-.5,age);
        c *= 1.-.23*hold-.14*load;
        light += fire(threads*1.26,tint);
        // Point moves from the orbit pivot to the bull. Its specular travels down the shaft.
        float edge = bell((p.x-mix(.59,-.104,smoothstep(-36.,-7.,age)))/.047);
        light += white * smoothstep(.40,.83,lum) * edge * bell(p.y/.094) * hold * .86;
        light += tint * bell((p.y-.001)*11.) * bell((p.x-.14)*2.) * (.09+load*.14);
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
    if (x>.5) {
        float cutover = bell(back/2.2);
        c *= 1.-.49*cutover;
        light += vec3(1.,.74,.45)*cutover*star(p,2.5);
        if (replay) {
            float run = smoothstep(0.,36.,back);
            c = mix(c,vec3(luma(c)),.51) * vec3(.61,.78,.91) * (1.-.55*v);
            float ribbon = plate(p,156+int(back));
            light += fire(ribbon*(1.21-.36*run),tint);
            light += (white+.25*tint)*star(p,.9)*(.5-.33*run);
            c = broadhead(c+light,p,glass);
            light = vec3(0.);
        } else if (broken) {
            c = brokenLens(p,shape,glass);
            light = vec3(1.,.72,.34)*(star(p,3.)+1.1*bell(r*3.))*exp(-glass*.76);
        }
    }
    c += light;
    // Typeset in normalized picture space, independent of the player's HUD scale.
    float reveal = x>.5 ? glass-26. : age-8.;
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

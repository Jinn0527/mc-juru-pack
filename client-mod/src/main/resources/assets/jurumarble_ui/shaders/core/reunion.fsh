#version 330
#extension GL_ARB_separate_shader_objects : require
uniform sampler2D Sampler0;
layout(location=0) in vec2 texCoord0;
layout(location=1) in vec4 vertexColor;
layout(location=0) out vec4 fragColor;

// 소원이 돌아오는 밤. One coordinate unit is the fitted picture height.
// A single texture is bound at a time, including the pre-HUD live portrait.
const vec3 amber=vec3(1.,.72,.40);
float sq(float x){return x*x;}
float pulse(float x,float span){return exp(-sq(x/span));}
float gate(float t,float a,float b,float r){
    return smoothstep(a-r,a+r,t)*(1.-smoothstep(b-r,b+r,t));
}
float hash(vec2 p){
    vec3 p3=fract(p.xyx*vec3(.1031,.11369,.13787));
    p3+=dot(p3,p3.yzx+19.19);
    return fract((p3.x+p3.y)*p3.z);
}
float noise(vec2 p){
    vec2 i=floor(p),u=fract(p);
    u=u*u*(3.-2.*u);
    return mix(mix(hash(i),hash(i+vec2(1,0)),u.x),
        mix(hash(i+vec2(0,1)),hash(i+1.),u.x),u.y);
}
float dust(vec2 p,float freq,float t){
    vec2 i=floor(p*freq);
    float k=hash(i);
    vec2 a=(fract(p*freq)-.15-.7*vec2(hash(i+17.),hash(i-3.)))/freq;
    float d=dot(a,a);
    float glow=exp(-d*75000.)*.12;
    float ray=exp(-min(abs(a.x),abs(a.y))*2100.)*exp(-d*23000.)*smoothstep(.98,1.,k);
    return smoothstep(.71,.995,k)*(.73+.27*sin(t*1.3+k*150.))*
        (exp(-d*(1300000.+22000.*freq))+glow+.33*ray);
}
vec3 meteor(vec2 p,vec2 head,vec2 dir,float t){
    vec2 v=p-head;
    float along=dot(v,dir),crossed=dot(v,vec2(-dir.y,dir.x));
    float shine=exp(-dot(v,v)*1200.)*.29+exp(-length(v)*250.)*1.8;
    float trail=exp(-abs(crossed)*710.)+.11*exp(-abs(crossed)*74.);
    return vec3(1.,.84,.59)*gate(t,0.,1.35,.30)*
        (shine+trail*exp(-abs(along)*6.)*(1.-smoothstep(-.001,.001,along)));
}
// Distant stars, curtains of light and the same mountains seen twice across the waterline.
vec3 lake(vec2 p,float t,float warmth,float fall,float horizon){
    float water=p.y-horizon;
    float ripple=0.,glint=0.;
    if(water>0.){
        vec2 r=vec2(p.x/(water+.08),1./(water+.08));
        ripple=(noise(r*vec2(1.4,8.)+t*vec2(.2,-1.))-.5)
            +.45*(noise(r*vec2(3.,18.)+t*vec2(-.2,1.6))-.5);
        glint=smoothstep(.13,.48,ripple);
        p.x+=ripple*water*.16;
    }
    float y=abs(water)*(1.+.38*ripple);
    float x=p.x+.052*sin(t*.082);
    float k=noise(vec2(x*4.,t*.065));
    float band=.19+sin(6.*x+.14*t)*.085+k*.10;
    float cloud=noise(vec2(x*7.-t*.05,y*4.+t*.065))+.43*noise(vec2(x*18.,y*9.));
    float veil=pulse(y-band,.17)*(.32+.68*k);
    float curtain=(.24+.72*noise(vec2(x*42.,t*.09)))*pulse(y-band+.065,.087);
    vec3 sky=vec3(.013,.025,.074)+vec3(.115,.146,.235)*exp(-4.7*y);
    sky+=vec3(.17,.093,.226)*pulse(y+.28*x-.26,.16)*cloud;
    sky+=mix(vec3(.018,.135,.135),vec3(.119,.057,.192),k)*
        (veil*cloud+curtain*.52);
    sky+=mix(vec3(.13,.037,.06),vec3(.59,.212,.082),warmth)*exp(-7.1*y);
    // Airglow along the bank shifts from blue to gold before the picture returns.
    sky+=warmth*(.23+.77*cloud)*vec3(.24,.071,.021)*pulse(y-.116,.13);
    vec2 s=vec2(x,horizon-y);
    sky+=vec3(.85,.9,1.)*(dust(s,25.,t)*.85+dust(s+3.5,69.,-t)*.50);
    if(fall>-.3 && fall<1.65)
        sky+=meteor(s,vec2(-.915,-.442)+fall*vec2(.343,.223),vec2(.838,.545),fall);
    float ridge=.083+.05*sin(x*9.)+.047*noise(vec2(x*13.,2.))+.016*noise(vec2(x*45.,22.));
    float bank=.015+.04*noise(vec2(x*21.,3.))+.012*noise(vec2(x*76.,2.));
    sky=mix(sky,vec3(.063,.073,.137)+.016*warmth,1.-smoothstep(ridge-.002,ridge,y));
    sky=mix(sky,vec3(.016,.030,.063),1.-smoothstep(bank-.002,bank,y));
    float shore=noise(vec2(x*38.,4.));
    sky+=amber*(.05+.31*warmth)*shore*pulse(y,.038);
    if(y<.055 || water>0.){
        float lanterns=pow(hash(vec2(floor(x*156.),40.)),4.)*shore;
        sky+=amber*lanterns*(water>0.?(.10+glint)*exp(-7.*water):
              1.4*pulse(y-.007,.0026)+.15*pulse(y-.007,.014));
    }
    if(water>0.){
        sky=sky*(.52+.20*ripple)+glint*vec3(.052,.075,.126);
        sky+=vec3(.018,.027,.06)*(1.-exp(-water*14.));
    }
    return sky;
}

// The eight outer wishes echo wishPlace(…, 8) in the opening ceremony.
// Each takes a different-length trip back down to the same horizon.
vec3 wishes(vec2 p,float t){
    const vec3 colors[6]=vec3[6](vec3(.45,.75,1.),vec3(1.,.60,.30),vec3(.55,1.,.70),
        vec3(1.,.48,.72),vec3(.76,.58,1.),vec3(1.,.86,.42));
    float depart=smoothstep(29.5,32.5,t);
    float horizon=.076+.04*depart;
    float depth=p.y-horizon;
    float wave=0.;
    vec2 v=p;
    if(depth>0.){
        vec2 lakeUV=vec2(v.x,1.)/(depth+.085);
        wave=noise(lakeUV*vec2(2.,14.)-vec2(.44,1.25)*t)-.5;
        v.x+=wave*(.013+.12*depth);
        v.y=horizon-depth*(1.19+.32*wave);
    }
    vec3 scene=lake(p,t,.19+.76*depart,-1.,horizon);
    vec3 light=vec3(0.);
    for(int i=0;i<8;i++){
        float n=float(i)-3.5,k=n/3.5;
        float show=smoothstep(28.88,29.68+.07*abs(n),t);
        vec2 star=vec2(.52*k,-.232+.09*k*k-.041*sin(4.2*n));
        float begin=30.02+.127*float(i);
        float u=clamp((t-begin)/1.37,0.,1.);
        float pass=u*(.34+.66*u);
        float age=t-begin-1.37;
        vec2 landing=vec2(.106+.379*k,horizon-.009);
        // Falling glints always move down and to the right.
        star.x-=.098;
        vec2 head=mix(star,landing,vec2(u,pass));
        vec2 d=v-head;
        float r=length(d);
        vec3 hue=mix(colors[i%6],amber,.39);
        float twinkle=.87+.16*sin(5.*t+4.5*n);
        float on=show*twinkle*(1.-smoothstep(.03,.51,age));
        // Curved taper, cut off exactly at each head and softened into the reflection.
        float path=clamp((v.x-star.x)/(landing.x-star.x),0.,u);
        float lag=u-path;
        vec2 trail=mix(star,landing,vec2(path,path*(.34+.66*path)));
        float stretch=1.+3.*lag;
        float width=.0019*stretch;
        float wake=exp(-lag*6.6)*smoothstep(0.,.18,u)*smoothstep(.0,.11,path);
        float flare=exp(-min(abs(d.x),abs(d.y))*850.-r*43.);
        light+=on*(hue*(.18*pulse(r,.056)+.59*pulse(r,.014)+
            wake*(.22*pulse(length(v-trail),width*5.)+pulse(length(v-trail),width)))
            +vec3(1.,.94,.78)*(2.4*pulse(r,.0047)+1.15*flare));
        if(depth>0.){
            float glimmer=(.43+wave)*exp(-depth*4.3);
            light+=hue*glimmer*.39*on*pulse(d.x,.018);
            float radius=length(vec2(p.x-landing.x,depth*3.8));
            float ring=radius-.223*sqrt(max(0.,age));
            light+=hue*exp(-max(age,0.)*2.5)*(.36+wave)*smoothstep(-.04,.09,age)*
                (.9*pulse(ring,.007)+.49*pulse(ring+.03,.006)+pulse(radius,.076));
        }
    }
    scene+=light*(depth>0.?.52+wave*.56:1.);
    // The shore catches the light before the real family portrait returns.
    float glow=smoothstep(32.03,33.4,t);
    vec2 glowUV=vec2(p.x,depth*1.55);
    scene+=vec3(1.,.56,.25)*glow*(.47*exp(-4.6*length(glowUV))
        +.17*exp(-8.*abs(p.x)-.17*abs(depth)));
    return scene*(1.-.29*dot(p,p)/(1.+dot(p,p)));
}

// Open with the fire. Breathe out for the board and classroom, draw closer
// during play, then let the last flight settle back into the lake.
float chapter(float t){
    return .82+.125*smoothstep(-.55,6.85,t)
        +.044*gate(t,13.95,29.65,1.8)
        -.044*gate(t,29.65,37.1,1.9)
        +.045*gate(t,37.1,44.8,1.3)
        +.026*gate(t,45.,53.6,1.35)
        -.121*smoothstep(54.,60.,t);
}
float portrait(float t){
    return .929-.065*smoothstep(0.,2.12,t)
        +.054*gate(t,7.7,19.55,3.4)
        -.039*gate(t,21.85,29.7,1.85)
        -.025*smoothstep(33.42,36.7,t);
}
vec4 track(int i,ivec2 dim){
    return texelFetch(Sampler0,ivec2(i%dim.x,dim.x+i/dim.x),0);
}
float opacity=1.,layerAlpha=1.,liveFrame=255.;
vec2 position=vec2(0.);
vec3 camera=vec3(.5,.5,1.);
float angle=0.,phase=1.;
int effect=0;
void animate(int source,bool still){
    ivec2 dim=textureSize(Sampler0,0);
    int i=(source-3)*3;
    layerAlpha=track(i,dim).a;
    liveFrame=round(track(i+1,dim).a*255.);
    camera=(track(i,dim).rgb*256.+track(i+1,dim).rgb)/257.;
    vec4 fx=round(track(i+2,dim)*255.);
    angle=radians((fx.r*256.+fx.g-32768.)/90.);
    effect=still?0:int(fx.b);
    phase=smoothstep(0.,255.,fx.a);
    if(effect==0||phase>=1.)return;
    opacity=phase;
    if(effect==2||effect==3)opacity=smoothstep(.36,.64,phase);
    if(effect==4||effect==5){
        position.x=(effect==4?1.:-1.)*(1.-phase);
        opacity=1.;
    }
    if(effect==8||effect==9){
        camera.z*=.56+.44*phase;
        if(effect==9)angle+=1.15*(1.-phase);
    }
}
float reveal(vec2 uv){
    if(phase>=1.||effect==0)return 1.;
    if(effect==4||effect==5)return smoothstep(-.003,.003,.5-abs(uv.x-.5-position.x));
    float d=effect==6?length(uv-.5)*1.41421356:effect==7?abs(uv.x-.5)*2.:(uv.x+uv.y)*.5;
    if(effect==6||effect==7||effect==10)return smoothstep(-.04,.04,phase*1.08-.04-d);
    return opacity;
}
vec3 tone(vec3 color){
    if(effect==2||effect==3){
        float pulse=1.-smoothstep(0.,.5,abs(phase-.5));
        return mix(color,effect==2?vec3(1.,.96,.88):vec3(.015,.009,.02),pulse);
    }
    return color;
}
vec3 photo(vec2 uv,int source) {
    if(source==1)uv=.5+(uv-.5)*(1280./1440.); // remove the baked black filmstrip, preserve the picture
    if(source==2){
        vec2 size=vec2(textureSize(Sampler0,0));
        uv=.5+(uv-.5)*(min(size.x,size.y)/size)*vec2(1.,-1.);
    }
    if(source>=3){
        ivec2 dim=textureSize(Sampler0,0);
        float c=cos(angle),s=sin(angle);
        vec2 q=mat2(c,-s,s,c)*(uv-.5-position);
        vec2 point=camera.xy+q*camera.z/(abs(c)+abs(s));
        if(liveFrame<255.){
            // Editor only. The finale receives an already interpolated video texture.
            if(liveFrame>=128.){
                float frame=(liveFrame-128.)*.25;
                float a=floor(frame), b=min(a+1.,30.), side=float(dim.x)/6.;
                vec2 local=clamp(point*side,.5,side-.5);
                vec2 lo=(local+side*vec2(mod(a,6.),floor(a/6.)))/vec2(dim);
                vec2 hi=(local+side*vec2(mod(b,6.),floor(b/6.)))/vec2(dim);
                return mix(textureLod(Sampler0,lo,0.).rgb,textureLod(Sampler0,hi,0.).rgb,fract(frame));
            }
            float grid=liveFrame>=64.?8.:4.;
            float tile=mod(liveFrame,64.),side=float(dim.x)/grid;
            vec2 local=clamp(point*side,.5,side-.5);
            uv=(local+side*vec2(mod(tile,grid),floor(tile/grid)))/vec2(dim);
            return textureLod(Sampler0,uv,0.).rgb;
        }
        uv=clamp(point*float(dim.x),.5,float(dim.x)-.5)/vec2(dim);
    }
    return textureLod(Sampler0,uv,0.).rgb; // Photon can leave camera alpha at zero.
}
void main(){
    ivec3 data=ivec3(round(vertexColor.rgb*255.));
    int source=data.x;
    int mode=int(round(vertexColor.a*255.));
    if(source>=3)animate(source,mode==253);
    if(mode==253||mode==254){
        fragColor=vec4(tone(photo(texCoord0,source)),layerAlpha*reveal(texCoord0));
        return;
    }
    bool memory=source==0;
    float t=float(data.y*256+data.z)*.001;
    vec2 p=texCoord0;
    // Only replace built-in album frames. Explicit photos from the server keep priority.
    float openLake=source==1?smoothstep(28.38,29.12,t):0.;
    vec3 panorama=vec3(0.);
    if(openLake>0.){
        panorama=wishes(p,t);
        panorama=mix(panorama,vec3(1.,.937,.84),.27*pulse(t-33.384,.123));
        if(openLake>=1.){
            fragColor=vec4(panorama,1.);
            return;
        }
    }
    float motion=memory?chapter(t):portrait(t);
    vec2 extent=.5*motion*vec2(memory?16./9.:1.,1.);
    vec2 center=vec2(0.,memory?-.009*(1.-gate(t,10.,53.,2.)):-.018);
    vec2 q=p-center,uv=.5+q/(2.*extent);
    vec2 edge=abs(q)-extent;
    float d=max(edge.x,edge.y);
    float aa=max(fwidth(p.y),.0001);
    float warmth=memory? .31+.51*gate(t,-3.,6.5,2.)+.45*gate(t,30.,37.,2.)+.66*smoothstep(48.,59.,t)
        :.23+.58*smoothstep(19.,33.5,t);
    float fall=memory?-1.:t-(t<26.?20.9:31.9);
    vec3 color=vec3(0.);
    if(d>-aa||layerAlpha<1.){
        // The shoreline rises to meet the friends looking out over the lake in shot 21.
        float match=memory?0.:gate(t,21.13,25.22,1.94);
        color=lake(p,t,warmth*(1.-.85*match),fall,.20-.128*match);
        if(memory && t>56.7){
            float speed=(t-57.1)*.84;
            color+=meteor(p,vec2(-.059,-.517)+speed*vec2(.45,.066),vec2(.989,.145),speed);
        }
        if(!memory && t>8.9 && t<10.86){
            float speed=(t-9.2)*1.23;
            color+=meteor(p,vec2(.49,-.434)+speed*vec2(.328,.38),vec2(.653,.757),speed)*.59;
        }
        color*=.91-.46*exp(-max(0.,d)*20.);
        // Soft broken mirror of the actual lower edge, always outside the photograph.
        if(q.y>extent.y && edge.x<.015){
            float dist=q.y-extent.y;
            float wave=noise(vec2(p.x*17.,dist*310.-t*1.7))-.5;
            vec2 mirror=vec2(uv.x+wave*dist*.45,2.-uv.y+wave*dist*.57);
            color+=layerAlpha*photo(clamp(mirror,.001,.999),source)*(.29+wave*.17)
                *exp(-dist*28.)*(1.-smoothstep(-.02,.015,edge.x));
        }
    }
    if(d<aa){
        vec3 shot=photo(clamp(uv,0.,1.),source);
        float vig=smoothstep(.36,.714,length(uv-.5));
        if(memory){
            // Toasty fire / clear winter / evening. No cropping of the original HUD.
            shot*=vec3(.992,.988,1.025)+warmth*vec3(.047,.016,-.045);
            shot+=vec3(.006,.009,.018)*(1.-shot);
            shot*=1.-vig*.145;
            float dissolve=pulse(t-6.9,.66)+pulse(t-21.8,.55)+pulse(t-29.7,.43)
                +pulse(t-37.,.68)+pulse(t-54.,.73);
            shot+=amber*pow(1.-uv.x,3.)*(.05+.21*dissolve)*(1.-shot);
        }else{
            float caption=smoothstep(33.85,34.5,t);
            shot*=1.-.085*vig;
            shot*=1.-caption*.64*smoothstep(.66,.96,uv.y);
        }
        color=mix(color,shot,layerAlpha*(1.-smoothstep(-aa,aa,d)));
    }
    // A strip of light catches the print on four phrase changes, never over faces.
    float cue=memory?pulse(t-6.9,.57)+pulse(t-30.,.52)+pulse(t-54.,.84):
        pulse(t-2.1,.32)+pulse(t-10.47,.31)+pulse(t-19.56,.40)+pulse(t-33.38,.5);
    color+=layerAlpha*vec3(.62,.30,.10)*cue*exp(-abs(d)*19.)*pulse(q.y+.08,.32);
    color+=layerAlpha*vec3(1.,.81,.62)*exp(-abs(d)*630.)*.22;
    if(!memory){
        float turn=pulse(t-19.56,.34)+.74*pulse(t-22.,.22)+pulse(t-33.38,.35);
        color+=amber*turn*.22*exp(-abs(p.x+.43)*8.);
        float shutter=.58*pulse(t,.102)+.27*pulse(t-33.384,.123);
        color=mix(color,vec3(1.,.937,.84),shutter);
        color*=1.-smoothstep(2172./60.,2219./60.,t);
    }
    fragColor=vec4(tone(mix(color,panorama,openLake)),reveal(uv));
}

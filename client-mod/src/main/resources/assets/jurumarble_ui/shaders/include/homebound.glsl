// The shoreline, train and astronomical clock live in the same space. No screen-space
// reflection texture: the lake uses the same geometry viewed from below the surface.
const vec3 HONEY=vec3(1.,.59,.23), ICE=vec3(.47,.81,1.);
const float TAU=6.2831853;

vec3 clockCentre(){return P(-220.)+vec3(0.,4.9,0.);}
float pointLight(vec2 p,float w){
    vec2 q=abs(p)/w;
    float d=length(q);
    return .68*exp(-.73*d)+.32*exp(-.156*d)+1.6*exp(-min(q.x,q.y)*3.-d*.19);
}
float fine(float d,float w,float px){
    return (1.-smoothstep(max(0.,w-px*.55),w+px*.7,abs(d)))*min(1.,(2.*w)/px);
}
vec2 polar(float a){return vec2(sin(a),cos(a));}

vec3 midnight(vec3 ro,vec3 rd,float px,vec3 col) {
    if(t<10.4 || rd.z>-.01)return col;
    vec3 centre=clockCentre();
    float k=(centre.z-ro.z)/rd.z;
    if(k<0.)return col;
    vec2 p=(ro.xy+rd.xy*k-centre.xy)/14.6;
    float r=length(p), w=max(.001,px*k/14.6);
    float a=atan(p.x,p.y+1.e-7);
    float arrive=ease(10.4,13.6,t), strike=ease(16.7,17.85,t), open=ease(17.54,19.86,t);
    float lit=1.-ease(1.1,1.94,r);
    col+=vec3(.23,.13,.15)*arrive*lit;
    if(r>1.49)return col;
    float minute=a*60./TAU, hour=minute*.2;
    float tooth=abs(fract(minute+.5)-.5)*TAU/60.;
    float jewel=abs(fract(hour+.5)-.5)*TAU/12.;
    float small=fine(tooth,.003,w)*ease(.814,.827,r)*(1.-ease(.87,.885,r));
    float large=fine(jewel,.005,w)*ease(.74,.76,r)*(1.-ease(.87,.885,r));
    float rim=fine(r-1.,.005,w)+.65*fine(r-.973,.0019,w)+.48*fine(r-.914,.002,w);
    float lace=fine(r-1.076-.018*cos(12.*a),.0017,w)+fine(r-1.076+.018*cos(12.*a),.0017,w);
    float orbit=fine(r-1.28,.0016,w)*(.38+.31*cos(3.*a+.67*t));
    float diamond=abs(r-1.18)+1.1*jewel;
    float spire=fine(diamond-.067,.0028,w)+.63*fine(diamond-.04,.0015,w);
    float orbit2=fine(r-1.148,.0014,w)*(.39+.23*cos(12.*a));
    float details=.73*spire+orbit2+small*.68+large+rim+.42*lace+orbit;
    float spark=pointLight(vec2(r-.954,jewel),.012);
    float dust=pointLight(vec2(r-1.28,abs(fract((a-.053*t)*4./TAU+.5)-.5)*1.57),.01);
    // Two hands meet at midnight. The four shoulders of the hourglass light up in turn.
    vec2 hourHand=polar(-.57*(1.-ease(12.3,17.46,t)));
    vec2 minuteHand=polar(-5.27*(1.-ease(11.8,17.46,t)));
    float h;
    float hand=segment(p,-hourHand*.103,hourHand*.485,h);
    float nib=segment(p,-minuteHand*.166,minuteHand*.724,h);
    float hands=fine(hand,.008,w)+fine(nib,.0036,w)+.38*exp(-72.*min(hand,nib));
    float glint=pointLight(p-minuteHand*.724,.011);
    vec2 b=abs(p);
    float glass=min(segment(b,vec2(0),vec2(.279,.38),h),segment(b,vec2(0,.38),vec2(.279,.38),h));
    float vessel=fine(glass,.0041,w)+.48*exp(-glass*42.)+pointLight(b-vec2(.279,.38),.009);
    float pulse=exp(-5.*abs(r-1.36*ease(17.3,18.97,t)));
    vec3 dial=GOLD*(details+hands*(1.-strike))+HONEY*(exp(-26.*abs(1.-r))*.37+.47*pulse);
    dial+=(spark+.45*dust+glint*(1.-strike))*vec3(1.,.91,.73);
    // Keep the clock legible against the star map behind its face.
    col=mix(col,col*.43+vec3(.036,.026,.079),arrive*(1.-ease(.859,1.,r))*(1.-open));
    float fade=1.-ease(17.69,19.52,t);
    return col+arrive*(dial*fade+vec3(1.,.84,.58)*vessel*strike*(1.-open)
        +pointLight(p,.018+.046*open)*vec3(1.,.84,.61)*(.49+strike));
}

vec3 landscape(vec3 ro,vec3 rd,float px) {
    vec3 d=rd;
    // A thin band of low, far mountains stays in view as the train takes off.
    float alt=abs(ro.y)*.0019;
    float y=d.y+alt;
    vec2 horizon=d.xz*6.+ro.xz*.012;
    float fjord=.014+.093*noise2(horizon)+.046*noise2(horizon*3.4)+.021*noise2(horizon*9.3)+.006*noise2(horizon*52.);
    float nearer=.009+.054*noise2(horizon*1.7+34.)+.016*noise2(horizon*10.)+.006*noise2(horizon*55.);
    float dusk=ease(7.,16.,t);
    vec2 st=vec2(fract(atan(d.x,d.z)/TAU+.5),.5-asin(clamp(d.y,-1.,1.))/PI);
    vec3 field=textureLod(TexC,st,0.).rgb;
    float glow=exp(-4.*abs(y-.07));
    vec3 c=vec3(.019,.024,.084)+field*vec3(.58,.57,.76);
    c+=mix(vec3(.217,.263,.443),vec3(.45,.21,.284),dusk)*glow;
    // Folds in a curtain of northern light, anchored to the sky rather than the camera.
    vec2 m=d.xz/(max(.04,y)+.16);
    float layer=noise2(.81*m+t*.033)+.34*noise2(2.1*m+3.);
    float stream=1.-abs(sin(layer*4.+m.x*.74+t*.078));
    float ray=noise2(m*vec2(97.,13.))*.26+.76;
    vec3 aurora=mix(vec3(.03,.63,.54),vec3(.49,.21,.67),sat(.46+.54*sin(2.6*m.y+.29*t)));
    c+=aurora*ray*(.65*stream*stream+.12)*ease(.03,.36,y)*(1.-ease(.44,1.08,y));
    c+=stars(d,px)*ease(.04,.22,y)*.72;
    // The last shooting star from the lake crosses the sky ahead of the train.
    if(t<6. && d.z<0.) {
        float phase=(t-1.56)/3.;
        vec2 end=vec2(-.84,.69)+vec2(1.56,-.62)*phase;
        vec2 q=d.xy/max(.14,-d.z)-end;
        float h;
        float line=segment(q,vec2(0),vec2(-.51,.204),h);
        c+=(HONEY*(.85*exp(-90.*line)+.95*fine(line,.0018,px))*(1.-h)*(1.-h)
            +vec3(1.,.86,.69)*pointLight(q,.005))*ease(.0,.21,phase)*(1.-ease(.73,1.02,phase));
    }
    c=mix(c,vec3(.117,.103,.204)+glow*vec3(.024,.034,.076),1.-ease(fjord-px,fjord+px,y));
    c=mix(c,vec3(.043,.052,.118)+.053*glow,1.-ease(nearer-px,nearer+px,y));
    c+=vec3(.16,.22,.34)*exp(-54.*abs(y));
    // Light from villages below the far bank, with air between successive headlands.
    float shore=noise2(horizon*5.);
    float windows=pow(hash21(floor(horizon*66.)),3.)*ease(.28,.78,shore);
    c+=HONEY*windows*(.93*exp(-420.*abs(y-.008))+.11*exp(-65.*abs(y-.008)));
    // As the line climbs above the clouds the lake recedes into a bed of mist.
    if(y<.018 && ro.y>0.){
        vec2 bank=rd.xz/max(.12,-rd.y)+ro.xz*.039;
        float vapour=.57*noise2(bank*1.37)+.29*noise2(bank*3.77)+.14*noise2(bank*11.34);
        c+=mix(vec3(.16,.14,.32),vec3(.55,.25,.42),dusk)*
            (.15+.69*ease(.28,.87,vapour))*(1.-ease(-.22,.016,y));
    }
    return midnight(ro,rd,px,c);
}

// Closest point of a track chord to the eye ray. Clamping to the chord makes the
// gold line continuous at bends even when the camera looks straight down the rails.
vec2 lineHit(vec3 a,vec3 b,vec3 ray,out float v){
    vec3 ab=b-a, perp=ab-dot(ab,ray)*ray;
    v=sat(-dot(a,perp)/max(dot(perp,perp),1.e-7));
    vec3 p=a+v*ab;
    float z=dot(p,ray);
    return vec2(length(p-ray*z),z);
}
vec3 railLight(vec3 ro,vec3 rd,float px,float depth){
    float gold=0., flame=0., sleeper=0., sparks=0.;
    float start=3.*floor((leadZ-26.)/3.);
    vec3 A=P(start)-ro, sideA=trackAxes(start)[0]*1.20;
    for(int j=0;j<19;j++){
        float z=start+float(j)*3.;
        if(z>tailZ+17.)break;
        vec3 B=P(z+3.)-ro,sideB=trackAxes(z+3.)[0]*1.20;
        vec3 m=(A+B)*.5;
        float mid=dot(m,rd);
        if(mid>-.8 && mid<depth+3. && length(m-rd*mid)<3.93) {
            for(int i=0;i<2;i++){
                float dir=i==0?-1.:1.;
                vec3 a=A+dir*sideA,b=B+dir*sideB;
                float h;
                vec2 line=lineHit(a,b,rd,h);
                if(line.y>.04 && line.y<depth){
                    float x=z+h*3.,w=max(.004,px*line.y);
                    float falloff=ease(leadZ-25.,leadZ-9.,x)*(1.-ease(tailZ+4.,tailZ+17.,x));
                    gold=max(gold,falloff*fine(line.x,.054,w));
                    flame=max(flame,falloff*(.57*exp(-line.x*8.)+.23*exp(-line.x*2.9)));
                    float d=length(a-rd*dot(a,rd));
                    if(dot(a,rd)>0.)sparks=max(sparks,falloff*(.94*exp(-d*5.)+fine(d,.087,w)));
                }
                float u=float(i)*.5;
                vec3 ctr=mix(A,B,u),bar=mix(sideA,sideB,u)*1.21;
                line=lineHit(ctr-bar,ctr+bar,rd,h);
                if(line.y>.04 && line.y<depth){
                    float x=z+3.*u;
                    sleeper=max(sleeper,(.39+.38*abs(2.*h-1.))*fine(line.x,.042,max(.004,px*line.y))
                        *ease(leadZ-21.,leadZ-7.,x)*(1.-ease(tailZ+2.,tailZ+13.,x)));
                }
            }
        }
        A=B;sideA=sideB;
    }
    return vec3(1.,.92,.63)*gold+HONEY*(flame+sleeper)+vec3(1.,.88,.55)*sparks;
}

// The points reflected on the lake travel up beside the train. At the last bend
// they settle on the face of the clock. The same path is used by the mirrored ray.
vec3 lightPath(float i,float time){
    float s=i/7.;
    float q=time-.18*i;
    float rising=ease(6.21,10.23,q);
    float lift=ease(10.18,12.64,q);
    float join=ease(12.7,15.76,q);
    float z=-D(time)+6.3-11.3*s-2.2*sin(q*1.89)-lift*(7.+s*6.);
    vec3 p=P(z);
    p.x+=mix(2.53+1.22*sin(i*1.51+time*.8),sin(i*4.8+time*1.29)*3.63,rising);
    p.y=mix(.178+.105*sin(i*3.76+time*2.14),p.y+3.35+1.3*sin(i+time*1.2),rising);
    p.y+=lift*(3.9+2.*sin(i*4.6));
    vec3 meeting=clockCentre()+vec3(polar(.5+TAU*(i/8.+(1.-join)*.17))*(18.7-4.9*join),0.);
    return mix(p,meeting,join);
}
vec3 runners(vec3 ro,vec3 rd,vec3 right,vec3 up,float depth,float px){
    if(t<4.46 || t>17.22)return vec3(0);
    vec3 result=vec3(0);
    for(int j=0;j<8;j++){
        float i=float(j);
        vec3 a=lightPath(i,t)-ro;
        float dist=dot(a,rd);
        if(dist<=0. || dist>depth+.01)continue;
        vec3 gap=a-dist*rd;
        float d=length(gap);
        float width=max(.018+.014*ease(9.,12.,t)+.057*ease(13.,16.,t),.56*px*dist);
        if(d>57.*width+3.7)continue;
        vec2 p=vec2(dot(right,gap),dot(up,gap));
        float star=pointLight(p,width)+.26*exp(-d/(width*12.));
        vec3 b=lightPath(i,t-.17)-ro;
        float u;
        vec2 trail=lineHit(a,b,rd,u);
        float trace=(1.-u)*(exp(-trail.x/width)+.21*exp(-trail.x/(width*3.6)));
        vec3 tint=mix(vec3(1.,.76,.38),vec3(.58,.87,1.),.5+.5*cos(i*2.34));
        result+=tint*(star+.74*trace);
    }
    return result*ease(4.45,5.34,t)*(1.-ease(15.83,17.17,t));
}

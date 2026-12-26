// 회상 사진 · 4×4. 다섯 번째 칸(4)은 이전 버전의 마을 사진, 여섯 번째(5)는 엔딩 문구.
vec3 albumFrame(int id,vec2 uv){
    return texture(TexJ,(vec2(id%4,id/4)+clamp(uv,vec2(.0015,.003),vec2(.9985,.997)))/vec2(4.,4.)).rgb;
}
// 물에 닿은 빛은 하늘로 떠오른다. 마지막에 같은 순서와 색으로 다시 만난다.
vec2 wishPlace(int i,int count){
    // 소원을 보낸 사람에게는 자신의 별이 가운데에 보인다. 관객은 원래 순서로 본다.
    int viewer=int(S.x+.5)-1;
    int seat=viewer>=0 && viewer<count?(i+count-viewer+count/2)%max(1,count):i;
    float n=float(seat)-.5*float(count-1);
    float k=n/max(2.9,float(count-1)*.5);
    return vec2(1.04*k,.464-.18*k*k+.082*sin(4.2*n)*float(count>1));
}
float wishLight(vec2 delta){
    vec2 d=abs(delta);
    return .035/(.034+dot(d,d))+1.22*exp(-10.*min(d.x,d.y)-2.9*max(d.x,d.y));
}

float mistCloud(vec2 p){
    mat2 turn=mat2(1.72,1.12,-1.12,1.72);
    float f=.0, a=.54;
    for(int j=0;j<5;j++){
        f+=a*noise2(p);
        p=turn*p+vec2(11.2,-5.1);
        a*=.48;
    }
    return f;
}
// 별빛과 물에 비칠 빛의 좌표를 공유한다.
vec3 deepNight(vec2 q,float sec,out float clearSky){
    clearSky=1.;
    float h=q.y;
    vec2 p=q+vec2(.031*sec,0.);
    float w=mistCloud(p*1.94+vec2(43.,1.));
    float b=mistCloud(p*4.+vec2(w*1.7,.024*sec));
    float ridge=p.x*.43-p.y+.703+.24*(w-.5)+.27*sin(1.98*p.x);
    float belt=exp(-ridge*ridge*4.1);
    float seam=exp(-ridge*ridge*19.);
    vec3 col=vec3(.023,.033,.107)+vec3(.067,.096,.20)*exp(-1.58*h);
    float stardust=w*b*2.8;
    col+=mix(vec3(.09,.174,.32),vec3(.32,.154,.328),b)*belt*stardust;
    col+=seam*vec3(.32,.22,.22)*stardust*ease(.37,.63,b)*(1.-.89*ease(.38,.59,w));
    // 산등성이에 드리운 청록의 오로라와 보랏빛 윗단.
    float x=q.x+.19*sin(q.x*2.9+.53*sec);
    float bank=.46+.13*sin(x*3.1+.4*sec)+.08*cos(x*4.6-.36*sec)+.052*(q.x*q.x);
    float offset=h-bank;
    float shaft=noise2(vec2(15.3*x+3.*h-.5*sec,h*.34))*.62+
                noise2(vec2(51.1*x+8.*h-.7*sec,h*.69))*.38;
    float veil=ease(-.16,.063,offset)*exp(-3.6*max(offset,0.))*(.43+.82*shaft*shaft);
    col+=mix(vec3(.022,.35,.342),vec3(.234,.131,.342),ease(-.04,.37,offset))*veil*(.16+.84*ease(.14,1.71,abs(q.x)));
    col+=vec3(.485,.18,.18)*exp(-4.42*h-.68*abs(q.x+.32))*(.56+w);
    col+=vec3(.068,.161,.316)*exp(-6.*h);
    for(int i=0;i<2;i++){
        vec2 pos=p*(i==0?9.:24.)+15.3;
        vec3 r=hash33(vec3(floor(pos),14.));
        vec2 e=fract(pos)-.18-.64*r.xy;
        float area=dot(e,e);
        float twinkle=.75+.25*sin(sec*(1.8+1.2*r.x)+31.*r.y);
        float amount=r.z*r.z*r.z*(.41+.42*belt);
        float star=i==0?exp(-area*380.)+.13*exp(-area*56.):.54*exp(-area*216.);
        col+=mix(vec3(.55,.72,1.),vec3(1.,.83,.73),r.y)*star*amount*twinkle;
    }
    // 먼 능선 두 겹과 가장 가까운 숲.
    if(h<.62){
        for(int j=0;j<3;j++){
            float k=float(j);
            float u=q.x*(1.+k*.38)+19.7*k+9.;
            float base=.092-.033*k+.052*(q.x*q.x);
            float y=base*(.69+.56*noise2(vec2(2.*u,5.)))+(.103-.034*k)*noise2(vec2(u*6.,3.2));
            y+=.034*noise2(vec2(14.*u,0.9))+.014*noise2(vec2(52.*u,3.3));
            if(j==2){
                float f=u*24.;
                float twig=.74-abs(fract(f)-.5);
                y+=twig*(.04+.053*abs(q.x))*hash11(floor(f));
            }
            vec3 hill=mix(vec3(.196,.187,.366),vec3(.028,.039,.104),k*.5);
            hill+=vec3(.15,.083,.10)*exp(-abs(q.x)*1.18-1.3*k);
            hill+=vec3(.105,.198,.274)*exp(-18.*h);
            float cover=ease(.005,-.004,h-y);
            col=mix(col,hill,cover);
            clearSky*=1.-cover;
        }
    }
    return col;
}

// ✦의 중심과 가느다란 빛살을 따로 움직인다.
vec3 pearl(vec2 e,float radius,vec3 hue,float gain){
    vec2 a=abs(e)/radius;
    float d=length(a);
    float line=min(a.x,a.y);
    float shape=1.-ease(.66,1.11,max(a.x,a.y)+line*2.84);
    float core=exp(-d*d*3.6)+.9*shape;
    float rays=.47*exp(-line*8.-d*.56)+.14*exp(-a.y*18.-d*.135);
    vec3 body=mix(hue,vec3(1.,.993,.949),.78)*core;
    return gain*(body+hue*(rays+.64*exp(-d*1.63)+.164*exp(-d*.31)+.065*exp(-d*.093)));
}
vec3 wishDust(vec2 p,float sec){
    vec3 col=vec3(0.);
    for(int j=0;j<3;j++){
        float k=float(j);
        vec2 cell=p*(6.7-2.82*k)+vec2(k*12.2,-sec*(.48-.095*k));
        vec3 r=hash33(vec3(floor(cell),4.2));
        vec2 e=fract(cell)-.29-.42*r.xy;
        e.x+=.131*sin(1.73*sec+8.*r.x);
        float d=dot(e,e);
        float bright=.5+.5*sin((1.28+r.x)*sec+27.*r.y);
        float dotLight=exp(-d*(1480.-702.*k))+.21*exp(-d*(176.-77.*k));
        col+=mix(vec3(.47,.73,1.),vec3(1.,.696,.38),ease(.15,.72,r.x))*
            dotLight*bright*bright*ease(.47,.92,r.z)*(.86-.275*k);
    }
    return col;
}

// 물결의 중심에서 먼 쪽일수록 수면을 얕게 바라본다.
vec3 lakeRipples(vec2 p,float age,float camera,float wind,out float trail,out float centerShift) {
    trail=-1.;
    centerShift=0.;
    if(age<=.0)return vec3(0.);
    float foreshortening=.28-.08*camera;
    const float slope=.245;
    vec2 v=vec2(p.x,p.y/foreshortening);
    float d=length(v)/max(.05,1.-slope*v.y);
    float radius=(.03+1.29*age/(1.+.31*age))*(1.-.16*camera);
    // 원근 투영된 타원의 위아래 교점의 중간으로 반사광을 옮긴다.
    float k=radius*slope;
    centerShift=-foreshortening*radius*k/(1.-k*k);
    trail=radius-d+.037*wind;
    float radial=exp(-28.*abs(trail));
    float wave=.5+.5*cos(33.*trail);
    float crest=wave*wave*wave*ease(-.09,.04,trail)*exp(-2.88*abs(trail));
    float shine=.42+.68*wind+.14*cos(23.*d);
    float face=exp(-27.*abs(trail-.158));
    vec3 gold=vec3(1.,.711,.323), aqua=vec3(.28,.78,1.);
    return mix(gold,aqua,ease(.12,1.74,age))*(.55*radial+.54*crest+.28*face)*shine*exp(-age*.51);
}
// 40~49초 이름이 지나갈 때와 60초부터 선물을 받는 동안은 화면을 가리지 않는다.
float photoWeight(float sec){
    if(sec<24.)return ease(21.43,22.13,sec);
    if(sec<50.)return windowAt(23.97,24.,39.32,40.);
    return windowAt(53.04,53.39,57.44,57.97);
}

// 각 사진의 여백 안에서만 움직인다. 단체 사진은 양 끝을 모두 남긴다.
vec3 printLight(vec2 c,int id,float phase){
    float aspect=max(T.z,2.2);
    float k=sat(phase);
    float drift=k*2.-1.;
    vec2 p=c*vec2(.5,-640./(600.*aspect));
    float direction=id%2==0?1.:-1.;
    float zoom=.938-.032*drift*direction;
    vec2 slide=vec2(.011*direction,.009)*drift;
    if(id==4||id==11||id==7||id==3){
        zoom=.966+.03*k;
        slide=vec2(0.,-.003*drift);
    }else if(id==2){
        slide=vec2(0.,-.014-.015*k);
        zoom=.975-.047*k;
    }
    vec2 uv=.5+p*zoom+slide;
    vec3 raw=albumFrame(id,uv);
    // 등불이 켜진 야간 마을과 햇빛 아래 경기장의 밝기 차이를 줄인다.
    vec3 col=raw*(1.081-.077*dot(c,c))+vec3(.021,.017,.031)*(1.-raw);
    vec2 lens=c*vec2(aspect,1.);
    float leak=length(lens-vec2(-2.23*direction+.28*drift,.84-.24*drift));
    col+=vec3(1.,.48,.146)*.13*exp(-leak*1.54);
    if(id==2){
        vec2 star=(uv-vec2(.549,.15))*vec2(2.14,1.);
        col+=vec3(1.,.62,.14)*(.10+.042*sin(4.5*k))*exp(-17.*dot(star,star));
    }
    return col;
}

vec3 villageFilm(vec2 c,float sec){
    if(sec<24.)return printLight(c,0,(sec-21.43)/2.57);
    if(sec>50.){
        // 별똥별에서 친구들이 올려다보는 시선으로, 다시 여덟 명이 다 보이는 사진으로.
        if(sec<54.375)return printLight(c,2,(sec-53.04)/1.335);
        if(sec<55.29)return printLight(c,3,(sec-54.375)/1.125);
        vec3 group=printLight(c,4,(sec-55.29)/2.68);
        if(sec<55.71){
            float x=ease(55.29,55.71,sec);
            group=mix(printLight(c,3,1.),group,x)+vec3(1.,.80,.54)*(.68*x*(1.-x));
        }
        return group;
    }
    // 24, 27, 30, 33, 36초가 첫 박. 한 마디 안에서 시점이 바뀔 때에는 바로 이어 붙인다.
    const int frames[10]=int[10](7,8,9,10,11,12,13,14,15,1);
    int i=clamp(int(floor((sec-24.)/1.5)),0,9);
    float k=sec-24.-1.5*float(i);
    if(i==9)k*=.60;
    vec3 col=printLight(c,frames[i],k/1.5);
    // 두 경기 사이에만 짧게 빛이 스친다. 그림자가 올 때 다음 장소가 보인다.
    if(sec>26.79 && sec<27.21){
        float d=1.68*((sec-27.)/.21)-c.x-.13*c.y;
        float reveal=ease(-.48,.36,d);
        col=mix(printLight(c,8,(sec-25.5)/1.5),printLight(c,9,(sec-27.)/1.5),reveal);
        col+=vec3(.228,.167,.107)*exp(-4.*d*d);
    }
    // 저녁 마을로 돌아올 때 밝은 곳부터 천천히 풀어지게 한다.
    if(sec>35.67 && sec<36.39){
        vec3 afternoon=printLight(c,14,(sec-34.5)/1.5);
        vec3 evening=printLight(c,15,(sec-36.)/1.5);
        float brightness=dot(afternoon,vec3(.26,.64,.10));
        float a=ease(35.82,36.21,sec+.31*(brightness-.5));
        col=mix(afternoon,evening,a)+vec3(.47,.24,.075)*a*(1.-a);
    }
    return col;
}

// 마지막 문구의 글자와 부드러운 번짐은 각각 G와 B에 있다.
// 두 문장 모두 제자리에 머물며 한 줄씩 천천히 밝아진다.
vec3 revealWish(vec3 col,vec2 p,int line,float at,float duration,float opacity){
    vec2 uv=vec2(.5+p.x/2.51,.5-p.y/.3922);
    if(opacity<=0. || t<=at || max(abs(uv.x-.5),abs(uv.y-.5))>.5)return col;
    vec2 ink=albumFrame(5,vec2(uv.x,(float(line)+uv.y)/3.)).gb;
    float fade=ease(.22*uv.x,.77+.23*uv.x,(t-at)/duration);
    float visible=opacity*fade;
    vec3 ivory=vec3(1.,.961,.887);
    col+=vec3(.94,.69,.44)*ink.y*(.041+.093*(1.-fade))*visible;
    return mix(col,ivory,visible*(1.-pow(max(0.,1.-ink.x),1.19)));
}

// 마지막 종소리와 함께 떨어지는 별. 머리와 꼬리, 호수의 반사광은 궤적을 공유한다.
const vec2 RIPPLE_CENTER=vec2(0.,-.638);
const float STAR_START=-.62;
const float STAR_RUN=2.60;
vec2 fallingPath(float u){
    return vec2(STAR_START+STAR_RUN*u,.920-u*(.204+.825*u));
}

vec3 partingStar(vec2 p,float depth,float wind,float ripple,float centerShift){
    float age=t-81.47;
    if(age<-.06 || age>1.64)return vec3(0.);
    float now=age/1.16;
    vec2 head=fallingPath(now);
    bool lake=depth>0.;
    vec2 v=p;
    float facet=0.,swell=0.;
    if(lake){
        // 수면을 비스듬히 바라보는 구도에 맞춰 반사 높이를 압축한다.
        // 호수의 원형 파문과 같은 위상을 써서 마루가 지나갈 때 반사광이 갈라진다.
        vec2 lakeOffset=p-RIPPLE_CENTER;
        lakeOffset.y-=centerShift;
        if(abs(lakeOffset.y)>.22 || abs(lakeOffset.x)>1.9)return vec3(0.);
        float fine=noise2(vec2(p.x*17.+.31*t,depth*206.-3.9*t));
        facet=.54*(wind-.5)+.46*(fine-.5);
        swell=sin(33.*ripple)*exp(-3.4*abs(ripple))*ease(-.14,.01,ripple);
        // 별이 파문의 중심을 지나는 순간의 고도를 반사축에 고정한다.
        float crossHeight=fallingPath((RIPPLE_CENTER.x-STAR_START)/STAR_RUN).y;
        float jitter=.32+.68*ease(.0,.28,length(lakeOffset));
        v.x+=jitter*(.086*facet+.014*swell);
        v.y=crossHeight-lakeOffset.y*4.8+jitter*(.208*facet+.060*swell);
    }
    float u=(v.x-STAR_START)/STAR_RUN;
    float behind=head.x-v.x;
    if(behind<-.27 || behind>2.4 || u<-.10 || u>1.09)return vec3(0.);
    float r=abs(v.y-fallingPath(u).y);
    float shine=ease(-.048,.027,now)*(1.-ease(.94,1.025,now));
    float ignition=exp(-pow(abs(age-.06)*9.,2.));
    vec2 d=abs(v-head);
    float dist=max(behind,0.);
    float width=.0095-.006*ease(0.,1.03,dist);
    float path=ease(-.034,.105,u)*(1.-ease(.94,1.025,u));
    float fade=ease(-.016,.018,behind)*exp(-2.8*dist)*(1.-ease(.87,1.32,dist));
    vec3 hot=vec3(1.,.90,.72);
    vec3 tail=mix(vec3(1.,.84,.64),vec3(.53,.73,1.),ease(.01,.54,dist));
    if(lake){
        // 수면에서는 점광원을 가로로 풀고, 부서지는 빛 뒤에 푸른 잔광을 남긴다.
        float glint=.94*exp(-d.x*d.x*840.-d.y*d.y*560.)+.355*exp(-d.x*d.x*135.-d.y*d.y*83.);
        float shaft=.182*exp(-d.x*d.x*144.-d.y*d.y*10.);
        float wake=.66*exp(-r*r*910.)+.22*exp(-r*r*100.);
        float center=exp(-3.1*v.x*v.x);
        float gain=(.68+.76*facet+.21*swell)*(.57+.65*center)*(1.-ease(1.29,1.85,abs(v.x)));
        // 별이 지나간 뒤에도 물결의 중심에서만 꼬리의 빛이 잠시 일렁인다.
        float after=ease(.01,.23,behind)*(1.-ease(.28,1.96,behind));
        float shimmer=exp(-13.*v.x*v.x-r*r*110.)*(.34+.46*facet);
        vec3 trace=mix(hot,vec3(.46,.72,1.),ease(.15,1.19,behind))*after*shimmer;
        return gain*(shine*(hot*glint+vec3(.51,.67,1.)*shaft)+tail*path*pow(fade,.63)*wake+trace);
    }
    float r2=dot(d,d);
    float halo=.45*exp(-r2*520.)+.086*exp(-r2*67.);
    float flare=exp(-min(d.x,d.y)*244.-max(d.x,d.y)*33.);
    float line=.89*exp(-r*r/(width*width))+.23*exp(-r*r*1170.)+.046*exp(-r*r*106.);
    return hot*shine*(1.+.55*ignition)*(1.8*exp(-r2*5300.)+.57*flare+halo)+tail*path*fade*line;
}

// 열차를 타기 전의 겨울. 모래시계에서 한 알이 떠오르면 실제로 소원을 빈 수만큼 별이 켜진다.
vec3 lastWish(vec3 col,vec2 c){
    vec2 p=c*vec2(max(2.2,T.z),1.);
    float night=ease(72.55,74.26,t);
    vec3 sky=vec3(.006,.009,.019)+vec3(.024,.034,.056)*exp(-1.2*dot(p,p));
    float chime=windowAt(80.53,81.46,81.54,83.12);
    // 글씨가 머무는 동안은 문구 주변을 비워 둔다. 문구가 사라질 때 수면을 다시 드러낸다.
    float echo=ease(80.44,82.21,t);
    float depth=-p.y-.39;
    float wind=noise2(vec2(p.x*6.,depth*93.-t*1.42));
    vec2 q=vec2(p.x,abs(depth)+.068*(wind-.5)*ease(.0,.32,depth));
    float clearSky,ripple=-1.,centerShift=0.;
    vec3 color=deepNight(q,5.48+.16*(t-73.),clearSky);
    if(depth>0.)color*=vec3(.6,.71,.92)*(.6+.36*wind);
    float vignette=.98-.24*dot(c,c);
    float air=.035+.103*ease(.41,1.20,length(p*vec2(.56,1.26)))+.72*echo;
    sky+=(color*air+wishDust(p,t-70.)*(.075+.36*echo))*vignette;
    sky+=vec3(.09,.046,.018)*chime*exp(-2.*dot(p-vec2(.0,.39),p-vec2(.0,.39)));
    if(depth>0.){
        sky+=lakeRipples(p-RIPPLE_CENTER,t-80.87,1.,wind,ripple,centerShift)*.71*echo;
        sky+=GOLD*echo*exp(-8.4*abs(p.x)-3.6*abs(p.y+.61))*.21*wind;
    }
    col=mix(col,sky,night);
    if(t<74.65){
        // 작은 불씨가 손을 떠날 때 고리처럼 휘었다가 한 점에서 멈춘다.
        for(int j=0;j<12;j++){
            float lag=.025*float(j);
            float age=t-lag;
            float rise=ease(72.36,74.22,age);
            vec2 where=vec2(.116*sin(2.*PI*rise),mix(.462,.486,rise)+.228*sin(PI*rise));
            vec2 v=p-where;
            float flame=j==0?wishLight(v*15.):.136*exp(-dot(v,v)*6700.);
            col+=vec3(1.,.78,.43)*flame*ease(72.23,72.58,age)*(1.-ease(73.93,74.58,age))*(1.-lag*3.1);
        }
    }
    int participants=clamp(int(min(S.z,Boom.w)+.5),0,10);
    int viewer=int(S.x+.5)-1;
    for(int i=0;i<participants;i++){
        float n=wishPlace(i,participants).x*3.5;
        float a=ease(73.32,74.54+.23*abs(n),t);
        vec2 at=wishPlace(i,participants);
        at.y+=.028*chime-.06*windowAt(78.92,80.31,80.82,82.34);
        float s=.67+.15*sin(1.96*t+4.5*n)+.36*exp(-6.*abs(t-76.-.31*n))+.40*chime;
        vec2 v=p-mix(vec2(0.,.486),at,a);
        vec3 glow=mix(tint(i),vec3(1.,.70,.33),i==viewer?.78:.39);
        col+=glow*s*a*(wishLight(v*32.)+.086*exp(-18.*dot(v,v)))*(1.-echo);
        col+=pearl(v,.028+.008*echo,glow,s*a*(.28+.91*echo));
    }
    // 별은 먼 능선 뒤로 지고, 물 위에 흩어진 빛은 파문 속에 남는다.
    col+=partingStar(p,depth,wind,ripple,centerShift)*(depth>0.?1.:clearSky);
    float hold=1.-ease(80.43,81.53,t);
    col=revealWish(col,p+vec2(0.,.009),0,73.63,1.69,hold);
    col=revealWish(col,p+vec2(0.,.312),1,75.92,1.62,hold);
    return col;
}

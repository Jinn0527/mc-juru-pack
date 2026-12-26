// 모두의 빛이 모인 뒤 가속해 호수를 길게 가른다. 같은 경로로 카메라와 물살을 계산한다.
const float SKIM_IN=12.20, SKIM_OUT=17.42, RUSH=13.15;
float rushX(float s){
    float swing=4.72*sin(1.24*(s-11.70));
    return mix(3.85*cos((s-13.5)*.87)*ease(9.15,13.25,s),swing,ease(10.57,12.83,s));
}
float rushZ(float s){
    float lead=min(1.48,max(0.,s-9.32));
    float dive=clamp(s-10.8,0.,1.4);
    float brake=clamp(s-SKIM_OUT,0.,1.8);
    float z=-1.38-.389*lead*lead-dive*(1.15144+(RUSH-1.15144)*dive/2.8);
    z-=RUSH*max(0.,s-SKIM_IN);
    return z+(RUSH-3.25)*(brake*brake/3.6+max(0.,s-SKIM_OUT-1.8));
}
vec3 lakeArc(float s){
    float rise=max(0.,s-SKIM_OUT);
    float y=mix(2.46+.27*ease(8.,10.42,s),WATER+.042,ease(10.81,12.32,s));
    y+=.626*rise*rise+1.20*ease(17.48,19.40,s);
    return vec3(rushX(s),y,rushZ(s));
}
float bankOverLake(float s){
    return .127*sin(1.24*(s-11.55))*ease(10.88,12.81,s)*ease(20.3,17.3,s);
}

void followLights(float sec,out vec3 ro,out vec3 f,out float zoom){
    float lift=ease(17.28,20.85,sec);
    float chase=ease(10.54,12.6,sec);
    float behind=4.83+.40*float(max(0,N-8));
    vec3 flock=lakeArc(sec);
    float bend=(sec-11.70)*1.24;
    float d=5.03+.71*cos(bend*1.65)+9.14*lift;
    vec3 nearBank=vec3(-1.8+4.98*ease(8.39,14.78,sec),
        1.61+.97*ease(8.91,11.12,sec),
        behind-(behind+17.65)*ease(9.03,20.13,sec));
    vec3 chaseCam=vec3(rushX(sec-.51)+2.11*sin(1.69*(sec-12.72)),
        WATER+1.41+.41*cos(bend*1.65)+.65*ease(13.55,12.,sec)+.75*lift,
        flock.z+d);
    ro=mix(nearBank,chaseCam,chase);
    vec3 target=flock;
    target.x=mix(flock.x*.62,flock.x+.91*cos(bend-.7),chase);
    target.y+=mix(-.97,.07,ease(9.,12.,sec))+.16*sin(bend)*chase-.72*lift;
    target.z=min(ro.z-4.55,flock.z);
    f=normalize(target-ro);
    zoom=1.67+.52*ease(9.34,10.96,sec)-.40*ease(11.01,12.8,sec)+.31*ease(13.6,15.83,sec)+.13*lift;
}

vec3 prayerPath(int i,float s,vec3 palmPoint,float wing,float phase){
    float wait=.65*lag(i);
    float floatUp=ease(4.87+wait,7.86+wait,s);
    vec3 high=vec3(pos[i].x+.129*sin(s*1.84+phase),2.15+.18*cos(1.44*s+phase),pos[i].z-.685-.19*cos(phase));
    vec3 beam=mix(palmPoint,high,floatUp);
    beam+=sin(PI*floatUp)*vec3(.142*cos(phase+floatUp*4.),0.,-.353);
    if(s<=7.72)return beam;
    float merge=ease(7.72+wait,11.34+.37*wait,s);
    float open=ease(18.44,21.85,s);
    float glide=ease(11.21,12.28,s)*ease(18.98,17.52,s);
    float chase=ease(10.2,12.5,s)*(1.-open);
    // 적은 인원도 물을 스치게 한다. 좌우 간격은 유지하고 높이와 도착 시차만 줄인다.
    float lane=abs(wing)*sat((min(S.z,Boom.w)-1.)/6.);
    float pushed=s-chase*mix(.39*lane+.079*cos(phase),.091*lane+.021*cos(phase),ease(10.8,11.8,s));
    vec3 path=lakeArc(pushed);
    float flap=sin(1.8*pushed+phase);
    float fan=cos(2.38*pushed+phase);
    float travel=ease(9.38,11.42,s);
    vec3 twist=vec3(wing*(1.35-.52*travel+open*7.47)+.29*flap,
        mix(.37*fan,.082+.092*fan,travel)+.31*lane+open*(1.05-2.93*wing*wing+.24*cos(phase)),
        .41*sin(phase)+.13*flap+open*(.81*cos(phase)));
    twist=mix(twist,vec3(wing*.69+.145*flap,.015+.105*lane+.023*fan,
        .13*sin(phase)+.072*flap),glide);
    twist.y+=.222*lane*sin(pushed*2.1+phase)*ease(.32,1.08,path.y);
    // 한 박자만 서로의 중심으로 감겨 들어갔다가 각자의 빛깔로 다시 벌어진다.
    float wrap=ease(9.12,10.93,s)*ease(12.03,11.04,s);
    vec3 braid=vec3(.133*sin(phase+3.2*s),.139*cos(phase+3.2*s),.071*sin(phase));
    return mix(mix(beam,path+twist,merge),lakeArc(s)+braid,wrap);
}

// 한 지점에 빛이 지나간 시각을 호수 좌표로 복원한다. 나중에 카메라가 지나도 물살은 그 자리에 남는다.
float crossTime(float z){return SKIM_IN+(rushZ(SKIM_IN)-z)/RUSH;}
vec2 wakeNormal(vec2 p,float sec){
    float stamp=crossTime(p.y);
    float age=sec-stamp;
    if(age<-.06 || age>1.32 || stamp<12.02 || stamp>17.68)return vec2(0.);
    float side=p.x-rushX(stamp);
    float crest=abs(side)-.18-4.13*age;
    float wake=ease(.32,-.53,crest)*ease(1.32,.38,age)*ease(-.06,.05,age);
    float salt=noise2(p*vec2(4.5,1.9)+vec2(-sign(side)*3.,1.37)*age);
    float slope=sin(19.*crest+salt*3.)*exp(-2.3*abs(crest));
    return vec2(.13*sign(side)*slope+.09*(salt-.5),.095*slope+.115*(salt-.5))*wake;
}

// 물마루 아래 물빛과 깨어지는 거품. 바깥쪽의 한 겹은 안쪽보다 느리게 식는다.
vec3 brokenWater(vec3 col,vec2 p){
    float stamp=crossTime(p.y);
    float age=t-stamp;
    float live=ease(12.06,12.46,stamp)*ease(17.71,17.32,stamp)*ease(-.07,.065,age)*ease(1.44,.24,age);
    if(live<=.001)return col;
    float side=p.x-rushX(stamp);

    float r=abs(side);
    float crest=r-.19-4.13*age;
    if(crest>.75)return col;
    vec2 q=vec2(r-2.06*age,p.y+2.12*age);
    float eddy=noise2(q*vec2(4.9,2.26));
    float a=noise2(q*vec2(14.,6.3)+eddy*3.1);
    float b=noise2(q*vec2(32.,12.4)-a);
    crest+=.22*(eddy-.5)+.10*(a-.5);
    float lip=exp(-abs(crest)*(10.-4.*age))+.35*exp(-abs(crest-.26)*17.);
    float foam=ease(.24,.78,a*.67+b*.33)*ease(.02,-.26,crest)*exp(.78*min(0.,crest));
    float trough=exp(-abs(crest+.47)*5.);
    float ripple=sin(16.*crest+eddy*3.)*.5+.5;
    float trail=exp(-r*r*2.)*(.18+.66*eddy)*(.63+.57*b);
    vec3 tint=mix(vec3(.088,.42,.71),vec3(.58,.91,1.),b);
    vec3 cold=tint*(.34*lip+.16*foam+.041*ripple*ease(.0,-.18,crest)+.058*trail);
    vec3 sheen=vec3(.92,.84,.64)*exp(-r*.81)*(.114*trail+.42*lip+.085*foam);
    float shadow=.63*trough+.35*ease(.1,-.21,crest);
    return col*(1.-shadow*live)+live*(cold+sheen);
}

// 분사 시각과 속도로 각 물방울의 현재 위치를 정한다. 전체 수면을 순회하지 않고
// 카메라가 보는 단면에서 필요한 속도 칸만 역으로 찾아 중력과 원근을 유지한다.
vec3 flyingDrops(vec3 ro,vec3 rd,float z){
    const float freq=37.;
    const float drift=2.73;
    float head=floor(t*freq);
    // 카메라와 함께 전진하면서 보이는 물방울의 상대속도
    vec2 eyeVelocity=vec2(5.85*cos(1.24*(t-12.21))+3.566*sin(1.69*(t-12.72)+1.571),
                          -.84*sin(2.046*(t-11.70)));
    vec2 cameraDrift=(rd.xy*(RUSH-drift)/max(-rd.z,.13)-eyeVelocity)*windowAt(12.16,12.59,17.54,18.47);
    float spark=0.;
    for(int i=0;i<24;i++){
        float id=head-float(i);
        float born=(id+.67*hash11(id))/freq;
        float age=t-born;
        if(age<.017 || born<12.13 || born>17.62)continue;
        float d=(rushZ(born)-age*drift-ro.z)/min(-.01,rd.z);
        if(d<.3 || d>=z || d>10.)continue;
        vec2 p=ro.xy+rd.xy*d-vec2(rushX(born),WATER);
        if(p.y<.0 || p.y>1.37)continue;
        // 물보라의 전진 성분에 좌우 속도와 중력을 합친다.
        float side=sign(p.x);
        vec2 delta=vec2(abs(p.x)-.155,p.y-.038+6.95*age*age);
        vec2 cell=floor(delta*(2.12/age));
        if(cell.x<2. || cell.x>14. || cell.y<0. || cell.y>12.)continue;
        vec3 h=hash33(vec3(cell,id*side));
        vec2 v=(cell+.23+.54*h.xy)/2.12;
        float shape=ease(2.88,.78,abs(v.x-3.81)) * ease(5.86,2.15,v.y);
        if(h.z>shape*.74)continue;
        vec2 off=delta-age*v;
        vec2 vel=v-vec2(0.,13.90*age)+cameraDrift*vec2(side,1.);
        float variation=fract(184.6*h.z+4.7*h.y);
        float size=.003+.0047*variation+.00164*d;
        float dist2=dot(off,off);
        float v2=max(.01,dot(vel,vel));
        float smear=min(.039,length(vel)*.0035);
        float along=dot(off,vel);
        dist2-=along*along/v2*(smear*smear/(size*size+smear*smear));
        float k=exp(-dist2/(size*size));
        float lit=ease(.023,.091,age)*ease(.54,.19,age)*ease(0.,.11,p.y)*ease(.74,3.38,d);
        spark+=k*lit*(.16+.84*variation)*ease(12.13,12.46,born)*ease(17.62,17.28,born);
    }
    return vec3(.49,.77,1.)*spark*.48;
}

vec3 waterRush(vec3 ro,vec3 rd,float z,vec3 col,vec3 hit,bool water){
    if(water)col=brokenWater(col,hit.xz);
    float lead=rushZ(t);
    if(rd.z>=-.01 || rd.y>.18)return col;
    float from=max(.21,(min(rushZ(12.04),lead+9.7)-ro.z)/rd.z);
    float to=min(9.6,(max(rushZ(17.68),lead-.65)-ro.z)/rd.z);
    if(from>=to || from>z || min(ro.y+rd.y*from,ro.y+rd.y*min(z,to))>WATER+1.52)return col;
    vec3 drops=flyingDrops(ro,rd,z);
    if(rd.y>=-.025)return col+drops;
    from=max(from,(ro.y-WATER-.74)/(-rd.y));
    to=min(to,z);
    if(to<=from)return col+drops;
    float body=0.,fizz=0.,haze=0.;
    float jitter=hash21(gl_FragCoord.xy);
    float stepSize=(to-from)/19.;
    for(int j=0;j<19;j++){
        float dist=from+(float(j)+jitter)*stepSize;
        vec3 p=ro+rd*dist;
        float h=p.y-WATER;
        float stamp=crossTime(p.z);
        float age=t-stamp;
        float power=ease(12.10,12.48,stamp)*ease(17.67,17.38,stamp)*ease(-.035,.075,age)*ease(.65,.13,age);
        if(power<.001)continue;
        float x=p.x-rushX(stamp);
        float edge=abs(x)-(.17+4.13*age);
        if(abs(edge)>1.)continue;
        vec2 p0=vec2(abs(x)-age*3.45,p.z+age*3.21);
        float chop=noise2(p0*vec2(6.8,3.2));
        float froth=noise2(p0*vec2(21.8,12.8)-chop+vec2(h,h*5.));
        float cap=power*(.106+.29*chop+.15*froth);
        float slope=edge-.56*h+.28*(chop-.5);
        float inside=abs(slope)/(.128+.37*age+.21*chop);
        float wall=ease(1.23,.13,inside)*ease(cap+.095,cap-.16,h)*power;
        float lip=ease(.28,.0,abs(h-cap+.12))*wall;
        body=max(body,(.32+.68*chop)*wall);
        fizz=max(fizz,(.14+.86*froth)*lip);
        haze+=.18*power*exp(-4.4*abs(slope)-3.15*h)*stepSize;
    }
    col=mix(col,vec3(.008,.047,.098)+vec3(.046,.087,.17)*body,body);
    float silver=fizz*fizz*.47+haze*.44;
    col+=vec3(.44,.72,1.)*silver;
    return col+drops;
}

vec3 hope(vec3 ro,vec3 rd,float z,vec3 col,int hid){
    if(t<2.43 || S.z<.5)return col;
    vec3 hit=ro+rd*z;
    bool water=z<62. && abs(hit.y-WATER)<.001;
    float wave=0.;
    if(water){
        wave=noise2(hit.xz*vec2(3.54,26.44)+vec2(.2,-.9)*t);

    }
    float glide=windowAt(11.13,12.21,17.45,19.17);
    if(t>12.02 && t<19.14)col=waterRush(ro,rd,z,col,hit,water);
    int count=clamp(int(min(S.z,min(S.y,Boom.w))+.5),0,10);
    float flight=ease(7.64,11.46,t);
    vec3 across=normalize(cross(rd,vec3(0,1,0)));
    vec3 above=cross(across,rd);
    for(int i=0;i<count;i++){
        float phase=2.4*float(i)+.7;
        float shine=ease(2.43+.62*lag(i),4.64+.31*lag(i),t);
        float wing=(float((i+1)/2)*(i%2==1?-1.:1.)+(count%2==0?.5:0.))*2./float(max(1,count-1));
        vec3 hands=pos[i]+transpose(mat[i])*(SIZE*vec3(0.,5.29,8.69));
        vec3 star=prayerPath(i,t,hands,wing,phase);
        vec3 color=mix(vec3(1.,.52,.15),mix(tint(i),vec3(1.,.74,.33),.23),ease(4.83,7.94,t));
        float power=shine*(1.-.21*glide)*(.90+.095*sin(5.2*t+phase));
        vec3 light=star-ro;
        float d=dot(light,rd);
        if(d<=.0)continue;
        float size=(.019+.00266*d)*(.95+.095*sin(phase+t*2.77));
        if(t<8.6 && hid>=0 && i==hid){
            vec3 delta=star-hit;
            col+=color*shine*(.049/(.062+dot(delta,delta)))*ease(8.58,6.2,t);
        }
        vec3 delta=light-rd*d;
        float dist2=dot(delta,delta);
        if(d<z+.054){
            float h=dist2/(size*size);
            vec2 sp=abs(vec2(dot(delta,across),dot(delta,above)))/size;
            float glint=exp(-min(sp.x,sp.y)*4.34-.41*max(sp.x,sp.y))*(.66+.44*cos(phase+t*3.53));
            float center=3.39*exp(-h*.74)+2.11*glint;
            float halo=1.34/(1.+.51*h)+.086*exp(-h*.0063);
            col+=power*(color*(center+halo)+vec3(.77*center));
        }
        if(water){
            vec3 mirror=light-vec3(0.,2.*(star.y-WATER),0.);
            vec2 dr=vec2(dot(mirror,across),dot(mirror,above));
            dr/=size;
            dr.x+=(1.92+3.45*glide)*(wave-.5);
            float b=dot(dr,dr*vec2(1.,.18));
            float surface=length(hit-star);
            col+=color*power*(1.-.61*glide)*(.105+.89*wave*wave)*(1.68/(1.+b*.56)+.182*exp(-b*.016)+.18*exp(-surface*2.93));
        }
        if(t<4.95 || d>z+5.1)continue;
        float cutoff=.61+ease(4.93,6.24,t)*.79+flight*3.54+ease(17.3,20.2,t)*2.54;
        if(dist2>cutoff*cutoff)continue;
        float life=mix(.69+.38*flight,.326,windowAt(11.20,12.5,17.56,20.2));
        // 궤적에서 멀리 떨어진 픽셀은 곡선을 세분할 필요가 없다.
        vec3 end=prayerPath(i,t-life,hands,wing,phase)-ro;
        vec3 edge=end-rd*dot(rd,end)-delta;
        vec3 nearLine=delta+edge*sat(-dot(delta,edge)/max(1e-7,dot(edge,edge)));
        if(dot(nearLine,nearLine)>1.84)continue;
        vec3 last=delta;
        float sight=d;
        float ribbon=0., mist=0., flecks=0.;
        for(int j=1;j<=12;j++){
            float a=float(j)/12.;
            vec3 p=prayerPath(i,t-a*life,hands,wing,phase)-ro;
            float depth=dot(p,rd);
            vec3 pt=p-rd*depth;
            vec3 l=pt-last;
            float u=sat(-dot(last,l)/max(1e-7,dot(l,l)));
            vec3 off=last+u*l;
            float k=1.-a+(1.-u)/12.;
            float taper=(.014+.009*flight)*(.55+.45*k)+.00072*depth;
            float h=dot(off,off)/(taper*taper);
            if(depth<z && depth>1. && glide<.99){
                // 떨어져 남은 빛 알갱이는 꼬리와 같은 곡선을 따라 흩어진다.
                float seed=phase+float(j)*7.66;
                vec3 smoke=vec3(.14*sin(seed*1.41),.13*cos(seed)+.11,.185*cos(seed*2.72));
                vec3 dust=pt+(smoke-rd*dot(smoke,rd))*a;
                float peak=.5+.5*sin(seed+t*6.26);
                flecks+=(1.-glide)*.59*peak*peak*ease(.75,1.47,depth)*exp(-dot(dust,dust)/(.000093+.0000043*depth*depth));
            }
            if(mix(sight,depth,u)<z+.03 && depth>.45){
                ribbon=max(ribbon,k*exp(-h*(1.56-.73*k)));
                mist=max(mist,k*exp(-h*.045));
            }
            last=pt;
            sight=depth;
        }
        col+=color*power*ease(4.95,6.0,t)*(1.-.53*glide)*(.57*ribbon+.062*mist+flecks);
    }
    return col;
}

// 바람을 따라 이동하는 공기 속에서 시선이 지나는 칸만 찾는다.
// z는 반사된 풍경까지가 아니라 인물, 지면, 수면 중 가장 가까운 표면까지의 거리다.
vec3 lakeSnow(vec3 ro,vec3 rd,float z,float sec){
    const float spacing=1.12;
    float farClip=min(z,9.6);
    if(farClip<=.47 || sec>=69.52)return vec3(0.);
    vec3 drift=vec3(.108*sec+.176*sin(.59*sec),-.384*sec,.087*sin(.72*sec)-.043*sec);
    vec3 eye=(ro-drift)/spacing;
    vec3 cell=floor(eye);
    vec3 stride=spacing/max(abs(rd),vec3(.00001));
    vec3 side=2.*step(vec3(0.),rd)-1.;
    vec3 nextFace=mix(vec3(1e8),(.5+.5*side-fract(eye))*side*stride,step(vec3(.00001),abs(rd)));
    // 가까운 눈송이는 초점이 흐리고 먼 하늘은 별이 잘 보이도록 눈발을 줄인다.
    float moon=1.-.67*ease(.15,.76,rd.y);
    float quiet=1.-.60*ease(38.,44.,sec)+.79*ease(12.,8.,sec);
    vec3 snow=vec3(0.);
    for(int k=0;k<17;k++){
        vec3 h=hash33(cell+vec3(8.4,15.,6.7));
        float seed=fract(dot(h,vec3(7.11,19.45,2.73)));
        if(seed<.56){
            vec3 offset=spacing*(cell+.20+.60*h-eye);
            // 같은 바람에서도 무게에 따라 흔들리는 위상과 낙하 속도가 다르다.
            float a=(1.07+1.63*seed)*sec+30.*h.y;
            offset+=vec3(.092*sin(a),.107*sin(.59*a+h.x*13.),.076*cos(a));
            float d=dot(offset,rd);
            vec3 miss=offset-rd*d;
            float r2=dot(miss,miss);
            if(d>.47 && d<farClip && r2<.009){
                float blur=1.-ease(1.,3.3,d);
                float size=.008+.010*h.x;
                float variance=size*size+.00054*blur+.000006*d*d;
                float energy=size*size/variance;
                float fade=ease(.47,1.32,d)*ease(9.6,5.6,d)*ease(0.,.05,farClip-d);
                vec3 p=ro+offset;
                float ground=ease(WATER,WATER+.11,p.y);
                vec3 lamp=p-lampAt;
                vec3 light=vec3(.60,.77,1.)*moon+.83*vec3(1.,.58,.21)/(.7+dot(lamp,lamp));
                snow+=light*(.125+.116*h.z)*ground*fade*energy*exp(-r2/variance);
            }
        }
        float stepAt=min(nextFace.x,min(nextFace.y,nextFace.z));
        if(stepAt>=farClip)break;
        vec3 axes=step(nextFace,vec3(stepAt));
        cell+=side*axes;
        nextFace+=stride*axes;
    }
    return snow*quiet;
}

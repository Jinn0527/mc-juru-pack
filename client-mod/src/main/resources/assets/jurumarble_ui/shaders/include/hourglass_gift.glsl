// 손에 받는 화면에는 소원을 빈 본인의 스킨과 겉옷을 쓴다.
vec3 cuppedHands(vec3 ray,vec3 bg,int index,float h,float closeIn){
    who=index;
    float width=skinAt(ivec2(0)).r>.5?3.:4.;
    float nearest=1.e4;
    vec3 col=bg;
    for(int i=0;i<2;i++){
        float side=i==0?-1.:1.;
        vec3 tip=vec3(side*(.146+.12*(1.-closeIn)),mix(-.69,h-.264,closeIn),-1.095);
        vec3 arm=normalize(vec3(side*.56,-.53,.74));
        vec3 lateral=normalize(cross(vec3(0,0,-1),arm));
        vec3 front=cross(lateral,arm);
        mat3 inv=transpose(mat3(lateral,arm,front));
        vec3 origin=(inv*(-tip))/.053-vec3(0,6,0);
        vec3 rd=inv*ray;
        for(int layer=0;layer<2;layer++){
            vec2 uv=i==0?vec2(layer==0?32.:48.,48.):vec2(40.,layer==0?16.:32.);
            vec3 n;vec4 color;
            vec3 dim=vec3(width,12.,4.);
            float z=box(origin,rd,vec3(0.),dim*.5,float(layer)*.21,uv,dim,color,n);
            if(z<0.||z>=nearest||(layer!=0&&color.a<.5))continue;
            nearest=z;
            vec3 worldN=transpose(inv)*n;
            vec3 light=vec3(0.,h,-1.13)-ray*z*.053;
            float key=max(0.,dot(worldN,normalize(light)));
            vec3 incident=vec3(.12,.19,.36)*(.64+.36*worldN.y)+vec3(.86,.52,.22)*(.22+.78*key)/(.45+dot(light,light)*4.);
            col=(.018+pow(color.rgb,vec3(1.65)))*incident;
        }
    }
    return col;
}

vec3 acceptGift(vec2 screen,vec3 bg){
    float sink=ease(69.48,71.48,t);
    float closeIn=ease(70.04,71.36,t);
    float raiseView=ease(71.98,74.47,t);
    float lock=windowAt(72.07,72.36,72.37,73.1);
    float settle=.025*exp(-3.*max(t-71.27,0.))*sin(6.*(t-71.27))*ease(70.96,71.29,t);
    float h=mix(.52,-.028,sink)+settle-.011*lock-.083*raiseView-.94*ease(72.38,74.09,t)+.006*sin(3.*t);
    vec2 p=screen*vec2(max(T.z,2.2),1.);
    vec3 ray=normalize(vec3(p,-2.33));
    float depth=mix(2.46,1.18,ease(69.48,71.42,t))+.157*raiseView;
    vec3 at=vec3(0.,h,-depth);
    vec2 mark=p-vec2(0.,2.33*h/depth);
    float dist=length(cross(ray,at));
    vec3 col=bg;
    int localSeat=int(S.x+.5)-1;
    if(localSeat>=0 && localSeat<W && localSeat<N && p.y<.34)
        col=cuppedHands(ray,col,localSeat,h,closeIn);
    float strength=1.-ease(69.59,70.83,t);
    if(dist<.77){
        vec3 base=col;
        vec3 gold=vec3(1.,.50,.12);
        col+=gold*(.015+.023*strength+.011*lock)/(.083+dist*dist);
        float orbit=0.;
        for(int j=0;j<16;j++){
            float f=float(j),a=f*2.4+t*2.8;
            vec3 q=vec3(cos(a)*.27,.29*sin(t*1.24+f*2.72),sin(a)*.26);
            float gap=length(cross(ray,at+q*(.85+strength)));
            orbit+=.31*exp(-gap*87.)+.96*exp(-gap*gap*4100.);
        }
        col+=gold*orbit*(1.-.95*ease(70.82,72.75,t));
        if(dist<.41)col=receiveModel(vec3(0.),ray,at,0.,t-68.6,col);
        float glint=length(mark);
        col+=gold*(strength+.10*lock)*(.112/(.044+glint*glint)+.67*exp(-abs(mark.y)*34.-glint*2.));
        col+=gold*lock*.38*exp(-abs(mark.y+.405)*86.-abs(mark.x)*3.);
        col=mix(base,col,1.-ease(.42,.75,dist));
    }
    return col;
}

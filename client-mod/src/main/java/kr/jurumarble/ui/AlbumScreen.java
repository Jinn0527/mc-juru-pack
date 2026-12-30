package kr.jurumarble.ui;

import java.nio.ByteBuffer;
import java.util.*;
import kr.jurumarble.ui.AlbumPhoto.Crop;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

final class AlbumScreen extends Screen {
    static final String[] SCENES={"","첫 단체사진","빈 별길 열차","출발 칸 주사위","라이어","초성퀴즈",
        "우주선","황금열쇠","양궁","치킨게임","AI 스무고개","컬러런","마이크로게임","모루 비","마이크와 무대",
        "눈싸움","벽 통과","TNT런","컬링","무궁화꽃","눈 내린 마을","유성","풍등","모래시계","타임캡슐","마지막 단체사진"};
    static final int W=510,H=348,X=238,Y=47,C=50,INK=0xff392a25,PALE=0xfff7ebd2,GOLD=0xffbb822d,
        DARK=0xff47302b,ACCENT=0xff783432,MUTED=0xff785e49;
    final AlbumDraft draft=new AlbumDraft();
    final int token=draft.token;
    private float scale;
    private int ox,oy,selected=2,page,dragSlot,dragIndex=-1;
    private int sx,sy;
    private boolean pan,dragged,askClose,confirmRemove,scenes;
    private Crop picked,drag;
    private AlbumPreview play;
    private AlbumKeys keys;
    private Director director;
    private void closeDirector(){
        if(director!=null){director.monitor.close();director.previous.close();director=null;}
    }
    private boolean directable(){
        return draft.canEdit()&&!scenes&&picked==null&&AlbumDraft.editable(selected)&&draft.slots[selected]!=null;
    }
    private AlbumMotion.Key clipboard;
    private int copiedChannel=-1;
    private final class Director {
        final int slot=selected;
        final Crop original=draft.slots[slot];
        final int count=FinaleShots.START[slot]-FinaleShots.START[slot-1];
        final AlbumTimeline line=new AlbumTimeline(original.path(slot),count);
        final CutMonitor monitor=new CutMonitor(slot,original,false);
        final Crop before=draft.slots[slot-1];
        final CutMonitor previous=new CutMonitor(slot-1,before,true);
        final AlbumMotion prior=before==null?AlbumMotion.initial(slot-1):before.path(slot-1);
        static final int LEFT=345,SPAN=141, GX=301,GY=187,GW=185,GH=45;
        final int sourceEnd=original.photo().sourceEnd();
        final boolean hasLive=original.photo().live();
        boolean playing,effects,scrub,live=hasLive;
        long start;
        int action;
        void seek(int frame){playing=false;scrub=true;line.seek(frame);}
        void pause(){playing=false;scrub=false;}
        void toggle(){
            if(playing){seek(line.frame);return;}
            if(line.frame==count-1)line.seek(0);
            start=System.nanoTime()-Math.round(line.frame*1e9/60);playing=true;
        }
        void transition(int type,int duration){
            line.replace(line.motion.with(new AlbumMotion.Effects(type,duration)));
            seek(0);toggle();
        }
        void adjust(double dx,double dy,double factor){
            pause();effects=false;
            var m=line.motion;
            double angle=Math.toRadians(m.angle(line.time()));
            double c=Math.cos(angle),s=Math.sin(angle),fit=Math.abs(c)+Math.abs(s);
            var v=m.at(line.time()).adjust((dx*c+dy*s)/fit,(dy*c-dx*s)/fit,factor);
            if(factor!=1){line.channel=1;line.value(v.size(),0);}
            else if(dx!=0||dy!=0){line.channel=0;line.value(v.x(),v.y());}
        }
        void copy(){clipboard=line.current();copiedChannel=line.channel;}
        void paste(){
            if(clipboard==null)return;
            pause();effects=live=false;line.channel=copiedChannel;
            line.put(clipboard.timed(line.current().tick()));
        }
        int mark(int frame){return LEFT+(int)Math.round(SPAN*frame/(count-1.));}
        int at(int x){return (int)Math.round((count-1)*(x-LEFT)/(double)SPAN);}
        int gx(double x){return GX+(int)Math.round(GW*x);}
        int gy(double y){return GY+GH-(int)Math.round(GH*y);}
        void scrubRow(int x,int y,boolean right,boolean twice){
            pause();line.channel=(y-40)/18;
            if(x<LEFT-5)return;
            int distance=6,hit=-1;
            for(var k:line.track().keys()){
                int d=Math.abs(x-mark(line.frame(k)));
                if(d<distance){distance=d;hit=line.frame(k);}
            }
            seek(hit>=0?hit:at(x));
            if(right){if(hit>=0)line.remove();return;}
            if(twice||hit>=0){
                if(hit<0)line.add();
                if(line.removable())action=3;
            }else action=4;
        }
        private int stripX(int frame){return 298+(int)Math.round(frame*192./sourceEnd);}
        private String seconds(double value){return String.format(Locale.ROOT,"%.2f초",value);}
        private void trim(AlbumMotion.Span s,int frame){
            pause();line.replace(line.motion.trim(s));line.seek(frame);
        }
        private void editLive(int x,int y){
            var s=line.motion.span();
            int n=s.duration(count);
            if(sourceEnd<=30&&n>0&&inside(x,y,294,229,200,17)){
                if(!s.rife()&&(!AlbumFlow.available()||!AlbumVideo.available())){
                    Album.note("RIFE 4.6과 FFmpeg가 필요해요");return;
                }
                trim(s.toggle(),line.frame);return;
            }
            if(inside(x,y,291,63,206,52)){
                int l=stripX(s.first()),r=stripX(s.last());
                action=x<=l+6&&x<(l+r)/2?9:x>=r-6?10:11;
            }else if(inside(x,y,292,145,202,22))action=12;
            else if(inside(x,y,294,177,64,17))trim(s.range(s.first(),s.last(),s.last()-s.first()),0);
            else if(inside(x,y,362,177,64,17))trim(s.range(s.first(),s.last(),count),0);
            else if(inside(x,y,430,177,64,17))trim(original.photo().initial(slot).span(),0);
            else if(inside(x,y,294,209,97,17))trim(s.range(s.first(),s.last(),Math.max(0,s.frames())),0);
            else if(inside(x,y,397,209,97,17))trim(s.range(s.first(),s.last(),-1),0);
        }
        private void dragLive(int x){
            var s=line.motion.span();
            int i=Math.clamp((int)Math.round((x-298)*sourceEnd/192.),0,sourceEnd);
            int length=Math.max(0,s.frames());
            if(action==9)trim(s.range(Math.min(s.last()-1,i),s.last(),length),0);
            if(action==10){
                var span=s.range(s.first(),Math.max(i,s.first()+1),length);
                trim(span,span.duration(count)-1);
            }
            if(action==11){
                double t=Math.clamp((x-stripX(s.first()))/(double)(stripX(s.last())-stripX(s.first())),0,1);
                pause();line.seek((int)Math.round(t*(s.duration(count)-1)));
            }
            if(action==12){
                int frames=Math.clamp(6+(int)Math.round((count-6)*(x-298)/192.),6,count);
                trim(s.range(s.first(),s.last(),frames),0);
            }
        }
        private void livePanel(GuiGraphicsExtractor g){
            var s=line.motion.span();int n=s.duration(count);
            int l=stripX(s.first()),r=stripX(s.last());
            text(g,"원본 구간",295,43,INK);
            text(g,seconds(s.first()/60.)+"  –  "+seconds(s.last()/60.),380,43,ACCENT);
            box(g,296,65,196,32,DARK);
            monitor.filmstrip(g,298,69,sourceEnd);
            box(g,298,69,l-298,24,0xbb231a18);box(g,r,69,490-r,24,0xbb231a18);
            box(g,l,66,r-l,3,0xffffc059);box(g,l,93,r-l,3,0xffffc059);
            for(int handle:new int[]{l,r}){
                box(g,handle-4,64,8,34,0xffffc059);box(g,handle-1,76,2,10,DARK);
            }
            int head=298+(int)Math.round((n==0&&original.photo().grid()==4?28:s.sample(line.frame,count))*192/sourceEnd);
            box(g,head,63,1,36,0xffffffff);diamond(g,head,62,3,ACCENT);
            boolean legacy=original.photo().grid()==4;
            text(g,legacy?"0초":"셔터 · 0초",297,103,MUTED);
            if(legacy)center(g,"셔터",stripX(28),103,MUTED);
            text(g,sourceEnd==18?"0.3초":sourceEnd==30?"0.5초":"1초",465,103,MUTED);
            text(g,"재생 시간",295,128,INK);
            text(g,n==0?"정지 사진":seconds(n/60.)+" / "+seconds(count/60.),383,128,ACCENT);
            int fill=192*Math.max(0,n-6)/(count-6);
            box(g,298,154,192,3,0xffd6c19e);box(g,298,154,fill,3,ACCENT);diamond(g,298+fill,155,5,ACCENT);
            button(g,294,177,64,"원래 속도",true,false);
            button(g,362,177,64,"컷 채우기",true,false);
            button(g,430,177,64,"구간 초기화",true,false);
            button(g,294,209,97,"라이브",true,n>0);
            button(g,397,209,97,"정지 사진",true,n==0);
            if(sourceEnd<=30&&n>0){
                boolean ready=AlbumFlow.available()&&AlbumVideo.available();
                button(g,294,229,200,s.rife()?"AI 보간  ·  켜짐 (RIFE)":"AI 보간  ·  꺼짐",ready||s.rife(),s.rife());
                center(g,!ready?"RIFE 또는 FFmpeg 준비 필요":s.rife()?"미리보기는 혼합 · 저장할 때 AI 보간":
                    n<count?"원본 재생 후 마지막 화면 유지":"원본 프레임만 사용",394,252,MUTED);
            }else center(g,n==0?"셔터를 누른 순간으로 고정":n<count?"재생 후 마지막 프레임 유지":"선택한 구간을 컷 전체에 재생",394,240,MUTED);
        }
        void drag(int x,int y,double dx,double dy){
            if(action>=9){dragLive(x);return;}
            switch(action){
                case 1 -> adjust(dx/scale/260,dy/scale/260,1);
                case 2 -> seek((int)Math.round((count-1)*(x-18)/260.));
                case 3 -> {pause();line.move(at(x));}
                case 4 -> seek(at(x));
                case 5 -> {
                    pause();
                    double v=Math.clamp((x-301)/185.,0,1);
                    switch(line.channel){
                        case 1 -> line.value(1/(1+3*v),0);
                        case 2 -> line.value(Math.round(v*720-360),0);
                        case 3 -> line.value(v,0);
                    }
                }
                case 6 -> {
                    int frames=6+(int)Math.round(Math.clamp((x-303)/180.,0.,1.)*(Math.min(count-1,48)-6));
                    line.replace(line.motion.with(new AlbumMotion.Effects(line.motion.effects().type(),frames)));
                    seek(frames/2);
                }
                case 7,8 -> {
                    pause();
                    var e=line.anchor().ease();
                    double a=Math.clamp((x-GX)/(double)GW,0,1),b=Math.clamp(1-(y-GY)/(double)GH,0,1);
                    if(action==7)line.curve(new AlbumMotion.Ease(a,b,e.x2(),e.y2(),0));
                    else line.curve(new AlbumMotion.Ease(e.x1(),e.y1(),a,b,0));
                }
            }
        }
        void release(){action=0;line.end();}
        void click(int x,int y,boolean right,boolean twice){
            release();line.begin();
            if(!effects&&!live&&inside(x,y,292,40,203,72)){scrubRow(x,y,right,twice);return;}
            if(right)return;
            if(inside(x,y,18,37,260,260))action=1;
            else if(inside(x,y,12,301,272,16))action=2;
            else if(inside(x,y,180,11,47,17)){pause();line.restore(false);}
            else if(inside(x,y,231,11,47,17)){pause();line.restore(true);}
            else if(inside(x,y,18,320,43,17)){pause();line.jump(-1);}
            else if(inside(x,y,65,320,55,17))toggle();
            else if(inside(x,y,124,320,43,17)){pause();line.jump(1);}
            else if(inside(x,y,294,11,200,17)){
                live=hasLive&&x>=430;effects=!live&&x>=(hasLive?363:396);
            }
            else if(inside(x,y,294,312,70,17))closeDirector();
            else if(inside(x,y,368,312,126,17)&&draft.canEdit()&&original==draft.slots[slot]){
                draft.change(slot,original.animated(line.motion),0);closeDirector();
            }else if(inside(x,y,294,266,64,17))adjust(0,0,1/1.12);
            else if(inside(x,y,362,266,64,17))adjust(0,0,1.12);
            else if(inside(x,y,430,266,64,17)){pause();line.replace(AlbumMotion.initial(slot).trim(line.motion.span()));seek(0);}
            else if(live)editLive(x,y);
            else if(effects){
                var e=line.motion.effects();
                for(int i=0;i<AlbumMotion.Effects.NAMES.length;i++)
                    if(inside(x,y,294+i%3*68,61+i/3*25,64,17))transition(i,e.frames());
                if(inside(x,y,296,187,196,20)&&e.type()!=0)action=6;
            }else if(inside(x,y,294,117,200,17)){
                pause();
                switch((x-294)/51){
                    case 0 -> line.add();
                    case 1 -> line.remove();
                    case 2 -> copy();
                    case 3 -> paste();
                }
            }else if(inside(x,y,294,139,200,28)){
                pause();
                if(line.channel==0&&x>446&&y<152)line.value(.5,.5);
                else if(line.channel!=0){
                    if(y<152&&x>446)line.value(line.channel==2?0:1,0);
                    else if(y>=152)action=5;
                }
            }else if(inside(x,y,GX-5,GY-5,GW+11,GH+11)){
                var e=line.anchor().ease();
                double a=Math.hypot(gx(e.x1())-x,gy(e.y1())-y);
                double b=Math.hypot(gx(e.x2())-x,gy(e.y2())-y);
                action=a<=b?7:8;
            }else if(inside(x,y,294,241,200,17)){
                pause();
                switch((x-294)/51){
                    case 0 -> line.curve(AlbumMotion.Ease.LINEAR);
                    case 1 -> line.curve(AlbumMotion.Ease.SMOOTH);
                    case 2 -> line.curve(new AlbumMotion.Ease(.55,0,1,1,0));
                    case 3 -> line.curve(new AlbumMotion.Ease(0,0,.45,1,0));
                }
            }
            if(action>1)drag(x,y,0,0);
        }
        void key(KeyEvent e){
            int k=e.key();
            if(k==InputConstants.KEY_ESCAPE){closeDirector();return;}
            if(k==32){toggle();return;}
            pause();release();
            boolean ctrl=(e.modifiers()&2)!=0;
            if(live&&!ctrl&&k!=262&&k!=263&&k!=268&&k!=269)return;
            if(ctrl){
                switch(k){
                    case 67 -> copy();
                    case 86 -> paste();
                    case 90 -> line.restore((e.modifiers()&1)!=0);
                    case 89 -> line.restore(true);
                }
            }else switch(k){
                case 263,262 -> {
                    int dir=k==263?-1:1;
                    if((e.modifiers()&1)!=0)line.jump(dir);else seek(line.frame+dir);
                }
                case 268 -> seek(0);
                case 269 -> seek(count-1);
                case 261,259 -> line.remove();
                case 75 -> line.add();
                case 265,264 -> {
                    int dir=k==265?1:-1;
                    var v=line.current();
                    switch(line.channel){
                        case 1 -> line.value(Math.clamp(v.a()-.01*dir,.25,1),0);
                        case 2 -> line.value(Math.clamp(v.a()+dir,-360,360),0);
                        case 3 -> line.value(Math.clamp(v.a()+dir*.01,0,1),0);
                    }
                }
            }
        }
        void diamond(GuiGraphicsExtractor g,int x,int y,int radius,int color){
            for(int i=-radius;i<=radius;i++){
                int w=radius-Math.abs(i);box(g,x-w,y+i,2*w+1,1,color);
            }
        }
        void graph(GuiGraphicsExtractor g){
            var a=line.anchor();
            var b=line.track().keys().get(line.segment()+1);
            var e=a.ease();
            text(g,"구간 곡선",295,172,INK);
            text(g,String.format(Locale.ROOT,"%.2f → %.2f초",line.frame(a)/60.,line.frame(b)/60.),394,172,MUTED);
            box(g,GX-5,GY-3,GW+11,GH+7,0xffead9bb);
            for(int i=0;i<=4;i++)box(g,gx(i*.25),GY,1,GH,0xffd4bf9b);
            for(int i=0;i<2;i++){
                double x=i==0?e.x1():e.x2(),y=i==0?e.y1():e.y2();
                for(int j=1;j<=36;j++){
                    double t=j/36.;
                    box(g,gx(i+(x-i)*t),gy(i+(y-i)*t),2,1,GOLD);
                }
            }
            int prev=gy(0);
            for(int i=0;i<=GW;i++){
                int h=gy(e.at(i/(double)GW));
                box(g,GX+i,Math.min(h,prev),1,2+Math.abs(h-prev),ACCENT);prev=h;
            }
            double t=Math.clamp((line.tick()-a.tick())/(double)(b.tick()-a.tick()),0,1);
            box(g,gx(t),GY,1,GH,0x77534033);
            diamond(g,gx(t),gy(e.at(t)),3,ACCENT);
            for(int i=0;i<2;i++){
                int x=gx(i==0?e.x1():e.x2()),y=gy(i==0?e.y1():e.y2());
                box(g,x-3,y-3,7,7,DARK);box(g,x-2,y-2,5,5,0xffffce69);
            }
            String[] presets={"선형","부드럽게","가속","감속"};
            for(int i=0;i<4;i++)button(g,294+51*i,241,47,presets[i],true,false);
        }
        void timeline(GuiGraphicsExtractor g,AlbumMotion.View v){
            int head=mark(line.frame);
            for(int i=0;i<4;i++){
                int y=40+18*i;
                boolean on=line.channel==i;
                box(g,294,y,200,17,on?0xffe3c58d:0xffeee0c7);
                text(g,AlbumMotion.LABEL[i],298,y+5,on?ACCENT:INK);
                box(g,LEFT,y+8,SPAN,1,0xffbca17d);
                for(int j=1;j<4;j++)box(g,LEFT+j*SPAN/4,y+5,1,7,0xffccb28b);
                for(var k:line.motion.tracks().get(i).keys()){
                    int x=mark(line.frame(k));
                    boolean active=on&&line.frame(k)==line.frame;
                    diamond(g,x,y+8,active?5:3,on?ACCENT:MUTED);
                    if(active)diamond(g,x,y+8,2,PALE);
                }
            }
            box(g,head,36,1,78,0xc8752926);box(g,head-2,34,5,4,ACCENT);
            button(g,294,117,47,"+ 키",line.selected()<0,true);
            button(g,345,117,47,"삭제",line.removable(),false);
            button(g,396,117,47,"복사",true,false);
            button(g,447,117,47,"붙이기",clipboard!=null,false);
            double a=line.current().a();
            String value=switch(line.channel){
                case 0 -> String.format(Locale.ROOT,"X %.1f%%   Y %.1f%%",v.x()*100,v.y()*100);
                case 1 -> String.format(Locale.ROOT,"확대   %.2f배",1/a);
                case 2 -> "회전   "+Math.round(a)+"°";
                default -> "불투명도   "+Math.round(a*100)+"%";
            };
            text(g,value,297,141,INK);
            text(g,line.channel==0?"중앙으로":"초기화",450,141,ACCENT);
            if(line.channel==0)text(g,v.size()>.995?"먼저 휠로 확대하세요":"사진을 드래그해서 이동",297,155,MUTED);
            else{
                double pos=line.channel==1?(1/a-1)/3:line.channel==2?(a+360)/720:a;
                box(g,GX,159,GW,2,0xffcbb38a);box(g,GX,159,gx(pos)-GX,2,ACCENT);
                diamond(g,gx(pos),160,4,ACCENT);
            }
            graph(g);
        }
        void transitions(GuiGraphicsExtractor g){
            var e=line.motion.effects();
            text(g,"앞 장면에서 전환",295,42,INK);
            for(int i=0;i<AlbumMotion.Effects.NAMES.length;i++)
                button(g,294+i%3*68,61+i/3*25,64,AlbumMotion.Effects.NAMES[i],true,e.type()==i);
            int duration=e.duration(count);
            text(g,"전환 길이",295,170,MUTED);
            text(g,e.type()==0?"없음":String.format(Locale.ROOT,"%.2f초",duration/60.),449,170,INK);
            box(g,303,196,180,2,0xffcbb38a);
            if(e.type()!=0)diamond(g,303+(duration-6)*180/(Math.min(count-1,48)-6),197,4,ACCENT);
            center(g,"전환을 고르면 처음부터 재생돼요",394,223,MUTED);
        }
        void draw(GuiGraphicsExtractor g){
            if(playing){
                line.seek((int)((System.nanoTime()-start)*6e-8));
                if(line.frame==count-1)playing=false;
            }
            var m=line.motion;
            var view=m.at(line.time());
            box(g,0,0,W,H,DARK);box(g,3,3,W-6,H-6,PALE);
            box(g,286,8,1,H-16,0xffd3bc98);
            text(g,slot+"번  "+SCENES[slot],18,16,ACCENT);
            button(g,180,11,47,"실행 취소",line.canUndo(),false);
            button(g,231,11,47,"다시 실행",line.canRedo(),false);
            box(g,15,34,266,266,DARK);box(g,18,37,260,260,0xff000000);
            boolean still=!playing&&!scrub;
            if(!still&&m.effects().type()!=0&&line.frame<m.effects().duration(count))
                previous.draw(g,prior,FinaleShots.START[slot-1]-FinaleShots.START[slot-2]-1,true);
            if(!monitor.draw(g,m,line.frame,still))original.draw(g,18,37,260,view);
            int pos=18+(int)Math.round(260*line.time());
            box(g,18,308,260,2,0xffceb894);box(g,18,308,pos-18,2,ACCENT);
            for(var k:line.track().keys())diamond(g,18+(int)Math.round(260.*k.tick()/AlbumMotion.END),309,3,GOLD);
            box(g,pos-1,303,3,12,ACCENT);
            button(g,18,320,43,"이전 키",line.frame>0,false);
            button(g,65,320,55,playing?"정지":"재생",true,true);
            button(g,124,320,43,"다음 키",line.frame<count-1,false);
            center(g,String.format(Locale.ROOT,"%.2f / %.2f초",line.frame/60.,(count-1)/60.),223,325,INK);
            button(g,294,11,hasLive?65:98,"키프레임",true,!effects&&!live);
            button(g,hasLive?363:396,11,hasLive?63:98,"화면 전환",true,effects);
            if(hasLive)button(g,430,11,64,"라이브",true,live);
            if(live)livePanel(g);else if(effects)transitions(g);else timeline(g,view);
            button(g,294,266,64,"축소",true,false);button(g,362,266,64,"확대",true,false);
            button(g,430,266,64,"기본 연출",true,false);
            String hint=live?"양쪽 손잡이로 사용할 구간 선택":effects?"스페이스로 재생 · 좌우로 한 프레임":
                my>=182&&my<=237&&mx>288?"금색 점을 끌어 속도를 조절하세요":
                my>=39&&my<=112&&mx>288?"더블 클릭 추가 · 드래그 이동 · 우클릭 삭제":
                "사진 이동 · 휠 확대 시 자동으로 키 추가";
            center(g,hint,394,293,MUTED);
            button(g,294,312,70,"취소",true,false);button(g,368,312,126,"적용 및 공유",draft.canEdit(),true);
        }
    }
    private int savedFor;
    private int discard=-1;
    private int focusPhoto;
    private void discardPhoto(){
        if(discard>0)Album.send(16,discard);
    }
    void shelfPacket(int op,int id,ByteBuffer b){
        if(op==13){
            if(id>0){draft.add(id);if(page>0)Album.note("공유함 첫 페이지에 새 사진이 도착했어요");}
            while(b.remaining()>=4){
                int key=b.getInt();
                var crop=draft.add(key);
                if(key==focusPhoto)picked=crop;
            }
            if(picked!=null&&focusPhoto!=0)page=draft.shelf.indexOf(picked)/5;
            focusPhoto=0;
            return;
        }
        for(var c:draft.shelf)if(c.photo().sharedId==id){
            if(op==15&&b.remaining()>=8)c.photo().part(b);
            if(op==17){
                if(picked!=null&&picked.photo()==c.photo())picked=null;
                if(discard==id)discard=-1;
                if(drag!=null&&drag.photo()==c.photo()){drag=null;dragged=false;}
                draft.shelf.remove(c);
                page=Math.min(page,Math.max(0,(draft.shelf.size()-1)/5));
            }
            break;
        }
    }
    private void stopPreview(){
        if(play!=null)play.close();
        play=null;
    }
    AlbumScreen(int first){
        super(Component.literal("시간의 사진첩"));
        focusPhoto=first;
        Album.send(1,token);
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void tick(){draft.tick();if(savedFor>0)savedFor--;}
    @Override public void removed(){
        closeDirector();stopPreview();Album.send(10,token);draft.close();
    }
    @Override public void onClose(){
        if(director!=null){closeDirector();return;}
        if(keys!=null){keys=null;return;}
        if(play!=null){stopPreview();return;}
        if(draft.saving)return;
        if(draft.dirty()&&!askClose&&!draft.stale){askClose=true;return;}
        super.onClose();
    }
    void packet(int op,ByteBuffer data){
        try{draft.receive(op,data);if(op==6)savedFor=35;if(op==19||op==20){if(director!=null&&draft.slots[director.slot]!=director.original){closeDirector();Album.note("다른 촬영자가 이 장면을 수정했어요");}savedFor=0;confirmRemove=false;drag=null;dragged=false;}}catch(RuntimeException e){draft.fail();}
    }
    static int hit(int x,int y){
        if(x<X||y<Y||x>=X+C*5||y>=Y+C*5||(x-X)%C>=47||(y-Y)%C>=47)return 0;
        return (y-Y)/C*5+(x-X)/C+1;
    }
    private int shelf(int x,int y){
        if(x<17||x>=207||y<266||y>=300||(x-17)%38>=34)return -1;
        int n=page*5+(x-17)/38;
        return n<draft.shelf.size()?n:-1;
    }
    private int px(double x){return (int)Math.floor((x-ox)/scale);}
    private int py(double y){return (int)Math.floor((y-oy)/scale);}
    private static boolean inside(int x,int y,int a,int b,int w,int h){
        return x>=a&&x<a+w&&y>=b&&y<b+h;
    }
    private void box(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){g.fill(x,y,x+w,y+h,c);}
    private void text(GuiGraphicsExtractor g,String s,int x,int y,int c){g.text(font,s,x,y,c,false);}
    private void center(GuiGraphicsExtractor g,String s,int x,int y,int c){text(g,s,x-font.width(s)/2,y,c);}
    private int mx,my;
    private void button(GuiGraphicsExtractor g,int x,int y,int w,String label,boolean enabled,boolean primary){
        boolean hover=enabled&&inside(mx,my,x,y,w,17);
        box(g,x,y,w,17,enabled?(hover?GOLD:primary?ACCENT:DARK):0xffcfbda1);
        center(g,label,x+w/2,y+5,enabled?0xfffff5df:0xff746554);
    }
    private void scene(GuiGraphicsExtractor g,int slot,int x,int y,int size,boolean original){
        var photo=AlbumDraft.editable(slot)?draft.slots[slot]:null;
        if(photo==null||original)AlbumPhoto.original(g,slot,x,y,size);
        else photo.draw(g,x,y,size);
    }
    static String timing(int i){
        int end=i==25?2220:FinaleShots.START[i];
        return String.format(Locale.ROOT,"%02d   %s   %.1f초 · %.1f초간",i,SCENES[i],FinaleShots.START[i-1]/60.,(end-FinaleShots.START[i-1])/60.);
    }
    private void keyPanel(GuiGraphicsExtractor g){
        box(g,0,0,W,H,0xb617100d);
        box(g,107,77,296,194,DARK);
        box(g,110,80,290,188,PALE);
        text(g,"사진첩 단축키",124,93,ACCENT);
        text(g,"버튼을 누른 뒤 원하는 키를 입력하세요",124,109,MUTED);
        for(int i=0;i<2;i++){
            int y=125+22*i;
            text(g,i==0?"사진 촬영":"사진첩 열기 / 닫기",124,y+5,INK);
            button(g,248,y,136,keys.listening==i?"입력 대기 중":keys.name(i),true,keys.listening==i);
        }
        text(g,"촬영하면 화면을 열지 않고 바로 공유해요",124,173,MUTED);
        button(g,124,191,95,"두 버튼 맞바꾸기",true,false);
        button(g,224,191,92,"마우스 4 / 5",true,false);
        button(g,321,191,63,"모두 해제",true,false);
        String issue=keys.issue();
        String hint=keys.listening>=0?"키 또는 옆 버튼 · Delete 해제 · Esc 취소":
            issue.isEmpty()?"마우스 4 · 아래 촬영     마우스 5 · 위 사진첩":issue;
        text(g,font.plainSubstrByWidth(hint,260),124,218,issue.isEmpty()?MUTED:ACCENT);
        button(g,124,239,124,"취소",true,false);
        button(g,257,239,127,"저장",keys.canSave(),true);
    }
    private void keyClick(int x,int y,int button){
        if(button!=InputConstants.MOUSE_BUTTON_LEFT){keys.mouse(button);return;}
        if(inside(x,y,248,125,136,17))keys.listening=0;
        else if(inside(x,y,248,147,136,17))keys.listening=1;
        else if(inside(x,y,124,191,95,17))keys.preset(0);
        else if(inside(x,y,224,191,92,17))keys.preset(1);
        else if(inside(x,y,321,191,63,17))keys.preset(2);
        else if(inside(x,y,124,239,124,17))keys=null;
        else if(inside(x,y,257,239,127,17)&&keys.canSave()){keys.save();keys=null;}
    }
    private void layout(){
        scale=Math.min((width-8f)/W,(height-8f)/H);
        ox=(int)((width-W*scale)/2);oy=(int)((height-H*scale)/2);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float partial){
        layout();mx=px(x);my=py(y);
        box(g,0,0,width,height,play!=null?0xff0b0810:0xb5100c18);
        if(play!=null){
            int frame=play.frame();
            if(frame>=FinaleStream.FRAMES)stopPreview();
            else if(frame<0){center(g,"엔딩 준비 중",width/2,height/2,PALE);return;}
            else if(play.draw(g,frame,draft)){
                String label=String.format(Locale.ROOT,"무음 미리보기   %02d / 25    ·    클릭으로 닫기",FinaleShots.cut(frame));
                box(g,4,4,font.width(label)+10,16,0xa0171214);
                text(g,label,9,8,PALE);return;
            }
        }
        g.pose().pushMatrix();g.pose().translate(ox,oy);g.pose().scale(scale,scale);
        if(director!=null){director.draw(g);g.pose().popMatrix();return;}
        if(play!=null){
            int frame=play.frame();
            if(frame>=2220)stopPreview();
            else{
                int i=FinaleShots.cut(frame);
                box(g,90,0,330,348,DARK);box(g,94,4,322,340,PALE);
                scene(g,i,102,12,306,false);
                center(g,(i==1||i==25?"현장 단체사진 자리":timing(i))+"    ·    클릭으로 닫기",255,327,INK);
                g.pose().popMatrix();return;
            }
        }
        box(g,2,4,W,H,0x960b0711);box(g,0,0,W,H,DARK);box(g,3,3,W-6,H-6,0xffb89154);
        box(g,4,4,215,340,0xfff0dfbe);box(g,222,4,284,340,PALE);
        for(int i=0;i<7;i++){
            box(g,213,32+i*46,15,4,DARK);box(g,213,32+i*46,15,2,0xffca9c51);
        }
        text(g,"시간의 사진첩",17,16,ACCENT);
        text(g,draft.shelf.size()+" / 96",92,16,MUTED);
        button(g,139,10,66,"단축키",!draft.saving,false);
        box(g,17,31,188,1,0xffc4a06f);
        int hover=hit(mx,my);
        int view=hover>0&&picked==null&&drag==null?hover:selected;
        box(g,19,38,184,184,0xfffff7e2);
        if(picked!=null)picked.draw(g,24,43,174);
        else scene(g,view,24,43,174,scenes);
        if(picked!=null){
            center(g,"드래그로 이동  ·  휠로 확대",111,229,INK);
        }else center(g,SCENES[view]+(draft.slots.length>view&&draft.slots[view]!=null&&!scenes?"  ·  교체됨":"  ·  기본"),111,229,INK);
        text(g,"공유함",17,250,INK);
        button(g,56,245,32,"빈 컷",draft.count()<23&&draft.canEdit(),false);
        center(g,(page+1)+" / "+Math.max(1,(draft.shelf.size()+4)/5),142,250,MUTED);
        button(g,92,245,20,"<",page>0,false);button(g,183,245,20,">",(page+1)*5<draft.shelf.size(),false);
        for(int i=0;i<5;i++){
            int a=17+i*38,n=page*5+i;
            box(g,a,266,34,34,0xffcfba95);
            if(n<draft.shelf.size()){
                var c=draft.shelf.get(n);
                if(picked!=null&&picked.photo()==c.photo()||shelf(mx,my)==n)box(g,a-1,265,36,36,GOLD);
                c.draw(g,a+2,268,30);
                if(c.photo().live()){box(g,a+1,267,12,10,DARK);text(g,"L",a+4,268,0xffffd467);}
            }
        }
        if(draft.shelf.isEmpty())center(g,(Album.shutter.isUnbound()?"/성소 찰칵":Album.shutter.getTranslatedKeyMessage().getString())+" · 첫 사진 촬영",109,279,DARK);
        button(g,17,311,60,"다시 찍기",!draft.dirty()&&!draft.saving,false);
        button(g,80,311,56,picked!=null?"구도 초기화":"연출 편집",picked!=null||directable(),directable());
        button(g,139,311,66,"앨범 닫기",!draft.dirty()&&!draft.saving,false);
        text(g,"엔딩 순서",X,15,INK);
        text(g,draft.count()+" / 23",302,15,ACCENT);
        button(g,350,10,65,scenes?"편집 보기":"기본 장면",true,false);
        button(g,418,10,67,"미리보기",draft.ready,false);
        int desc=hover>0?hover:selected;
        text(g,timing(desc),X,33,MUTED);
        for(int i=1;i<=25;i++){
            int a=X+(i-1)%5*C,b=Y+(i-1)/5*C;
            boolean lock=!AlbumDraft.editable(i),custom=!lock&&draft.slots[i]!=null;
            box(g,a,b,47,47,hover==i||selected==i?ACCENT:custom?GOLD:0xffd7c8ab);
            scene(g,i,a+2,b+2,43,scenes);
            box(g,a+2,b+2,16,11,custom?0xff915c13:0xce241c1d);
            text(g,(i<10?"0":"")+i,a+4,b+4,0xfffff4d6);
            if(lock){box(g,a+2,b+32,43,13,0xdb20161a);center(g,"단체사진",a+23,b+35,PALE);}
            if(custom){box(g,a+33,b+2,12,12,0xe84d231e);center(g,"×",a+39,b+4,PALE);}
            if(hover==i||selected==i)box(g,a,b+45,47,2,hover==i?0xffffd467:ACCENT);
        }
        text(g,shelf(mx,my)>=0&&!draft.dirty()?"클릭으로 선택 · 우클릭으로 공유함에서 빼기":savedFor>0&&!draft.dirty()?draft.status:draft.saving||draft.stale||!draft.ready||draft.dirty()||draft.conflict()?draft.status:
            picked!=null?"원하는 컷을 클릭하거나 사진을 끌어 놓으세요":
            "드래그로 순서 변경 · 우클릭으로 빼기",X,299,INK);
        button(g,X,315,54,"되돌리기",draft.canEdit(),false);
        button(g,296,315,48,"빼기",AlbumDraft.editable(selected)&&draft.slots[selected]!=null&&draft.canEdit(),false);
        button(g,348,315,55,"닫기",!draft.saving,false);
        button(g,407,315,78,draft.dirty()?"지금 적용":"자동 공유",draft.dirty()&&draft.canEdit(),true);
        if(dragged&&drag!=null){box(g,mx-21,my-21,42,42,PALE);drag.draw(g,mx-19,my-19,38);}
        if(discard>=0||askClose||confirmRemove){
            box(g,0,0,W,H,0xab130e0b);box(g,141,130,228,79,PALE);
            center(g,discard>=0?"모든 촬영자의 공유함에서 뺄까요?":askClose?"적용하지 않은 배치를 버릴까요?":"이 컷의 사진을 교체할까요?",255,145,INK);
            center(g,discard>=0?"이미 적용한 엔딩은 유지돼요":"공유함의 사진은 그대로 남아요",255,161,MUTED);
            button(g,163,180,86,"취소",true,false);button(g,259,180,86,discard>=0?"공유함에서 빼기":askClose?"버리고 닫기":"교체",true,true);
        }
        if(keys!=null)keyPanel(g);
        g.pose().popMatrix();
    }
    private void place(int slot,Crop c){
        if(!AlbumDraft.editable(slot)||!draft.canEdit()||c==null||!c.photo().fetched())return;
        selected=slot;scenes=false;picked=c;
        if(draft.slots[slot]!=null){confirmRemove=true;return;}
        draft.change(slot,c,0);picked=null;
    }
    private void clear(int i){
        if(AlbumDraft.editable(i)&&draft.canEdit()){
            selected=i;draft.change(i,null,0);picked=null;scenes=false;
        }
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice){
        int x=px(e.x()),y=py(e.y()),i=hit(x,y),n=shelf(x,y);
        if(director!=null){if(e.button()==InputConstants.MOUSE_BUTTON_LEFT||e.button()==InputConstants.MOUSE_BUTTON_RIGHT)director.click(x,y,e.button()==InputConstants.MOUSE_BUTTON_RIGHT,twice);return true;}
        if(keys==null&&!askClose&&!confirmRemove&&discard<0&&e.button()!=InputConstants.MOUSE_BUTTON_LEFT&&e.button()!=InputConstants.MOUSE_BUTTON_RIGHT&&
            Album.manage.matches(InputConstants.Type.MOUSE.getOrCreate(e.button()))){onClose();return true;}
        if(keys!=null){keyClick(x,y,e.button());return true;}
        if(play!=null){stopPreview();return true;}
        if(discard>=0||askClose||confirmRemove){
            if(inside(x,y,259,180,86,17)){
                if(discard>=0)discardPhoto();else if(askClose)super.onClose();
                else{draft.change(selected,picked,0);picked=null;}
            }
            discard=-1;askClose=confirmRemove=false;return true;
        }
        if(draft.saving)return true;
        if(e.button()==InputConstants.MOUSE_BUTTON_RIGHT){
            if(n>=0&&!draft.dirty())discard=draft.shelf.get(n).photo().sharedId;
            else if(i>0)clear(i);else picked=null;
            return true;
        }
        if(e.button()!=InputConstants.MOUSE_BUTTON_LEFT)return false;
        if(inside(x,y,139,10,66,17)){keys=new AlbumKeys();return true;}
        sx=x;sy=y;dragged=false;drag=null;dragSlot=0;dragIndex=-1;
        if(n>=0){dragIndex=n;drag=draft.shelf.get(n);if(picked!=null&&picked.photo()==drag.photo())drag=picked;picked=drag;return true;}
        if(i>0){
            if(!AlbumDraft.editable(i)){picked=null;selected=i;return true;}
            if(draft.slots[i]!=null&&(x-X)%C>=33&&(y-Y)%C<14){clear(i);return true;}
            if(picked!=null){place(i,picked);return true;}
            selected=i;dragSlot=i;drag=draft.slots[i];return true;
        }
        if(inside(x,y,24,43,174,174)&&picked!=null){pan=true;return true;}
        if(inside(x,y,56,245,32,17)&&draft.canEdit()){
            for(int k=1;k<=23;k++){
                int next=2+Math.floorMod(selected-2+k,23);
                if(draft.slots[next]==null){selected=next;scenes=false;break;}
            }
        }
        else if(inside(x,y,92,245,20,17)&&page>0)page--;
        else if(inside(x,y,183,245,20,17)&&(page+1)*5<draft.shelf.size())page++;
        else if(inside(x,y,17,311,60,17)&&!draft.dirty()){super.onClose();Album.capture();}
        else if(inside(x,y,80,311,56,17)&&directable())director=new Director();
        else if(inside(x,y,80,311,56,17)&&picked!=null)picked=new Crop(picked.photo());
        else if(inside(x,y,139,311,66,17)&&!draft.dirty())onClose();
        else if(inside(x,y,350,10,65,17)){scenes=!scenes;picked=null;}
        else if(inside(x,y,418,10,67,17)&&draft.ready)play=new AlbumPreview(draft);
        else if(inside(x,y,X,315,54,17)){draft.undo();picked=null;}
        else if(inside(x,y,296,315,48,17))clear(selected);
        else if(inside(x,y,348,315,55,17))onClose();
        else if(inside(x,y,407,315,78,17))draft.save();
        else picked=null;
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(director!=null){director.drag(px(e.x()),py(e.y()),dx,dy);return true;}
        if(pan&&picked!=null)picked=picked.adjust(dx/scale/174,dy/scale/174,1);
        if(drag!=null&&Math.abs(px(e.x())-sx)+Math.abs(py(e.y())-sy)>3)dragged=true;
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        int x=px(e.x()),y=py(e.y()),i=hit(x,y);
        if(director!=null){director.release();return true;}
        if(dragged&&drag!=null){
            if(dragIndex>=0)place(i,drag);
            else if(AlbumDraft.editable(i)&&dragSlot!=i){draft.change(i,drag,dragSlot);selected=i;scenes=false;}
            else if(inside(x,y,17,245,190,55))clear(dragSlot);
        }
        pan=dragged=false;drag=null;dragIndex=-1;dragSlot=0;
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(director!=null){if(inside(px(x),py(y),18,37,260,260))director.adjust(0,0,Math.pow(1.12,dy));return true;}
        if(keys!=null||discard>=0||askClose||confirmRemove||play!=null||draft.saving)return true;
        if(picked!=null&&inside(px(x),py(y),24,43,174,174))picked=picked.adjust(0,0,Math.pow(1.15,dy));
        else if(inside(px(x),py(y),14,240,194,65))page=Math.clamp(page-(int)Math.signum(dy),0,Math.max(0,(draft.shelf.size()-1)/5));
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e){
        if(director!=null){director.key(e);return true;}
        if(keys!=null){
            if(e.key()==InputConstants.KEY_ESCAPE){
                if(keys.listening>=0)keys.listening=-1;
                else keys=null;
            }else keys.input(e);
            return true;
        }
        if(e.key()==InputConstants.KEY_ESCAPE){
            if(discard>=0||askClose||confirmRemove){discard=-1;askClose=confirmRemove=false;}else onClose();
            return true;
        }
        if(discard<0&&!askClose&&!confirmRemove&&play==null){
            if(Album.manage.matches(e))onClose();
            else if(e.key()==InputConstants.KEY_DELETE)clear(selected);
        }
        return true;
    }
}

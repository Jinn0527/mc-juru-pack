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
        stopPreview();Album.send(10,token);draft.close();
    }
    @Override public void onClose(){
        if(keys!=null){keys=null;return;}
        if(play!=null){stopPreview();return;}
        if(draft.saving)return;
        if(draft.dirty()&&!askClose&&!draft.stale){askClose=true;return;}
        super.onClose();
    }
    void packet(int op,ByteBuffer data){
        try{draft.receive(op,data);if(op==6)savedFor=35;if(op==19||op==20){savedFor=0;confirmRemove=false;drag=null;dragged=false;}}catch(RuntimeException e){draft.fail();}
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
        String quick=keys.name(0).equals("미지정")?"촬영 명령어   /성소 찰칵":Minecraft.getInstance().options.keyShift.getTranslatedKeyMessage().getString()
            +" + "+keys.name(0)+"   ·   화면을 열지 않고 공유";
        text(g,font.plainSubstrByWidth(quick,260),124,173,MUTED);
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
            }
        }
        if(draft.shelf.isEmpty())center(g,(Album.shutter.isUnbound()?"/성소 찰칵":Album.shutter.getTranslatedKeyMessage().getString())+" · 첫 사진 촬영",109,279,DARK);
        button(g,17,311,60,"다시 찍기",!draft.dirty()&&!draft.saving,false);
        button(g,80,311,56,"구도 초기화",picked!=null,false);
        button(g,139,311,66,"촬영 종료",!draft.dirty()&&!draft.saving,false);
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
        text(g,shelf(mx,my)>=0&&!draft.dirty()?"클릭으로 선택 · 우클릭으로 공유함에서 빼기":savedFor>0&&!draft.dirty()?"엔딩에 적용 완료":draft.saving||draft.stale||!draft.ready||draft.dirty()||draft.conflict()?draft.status:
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
        else if(inside(x,y,17,311,60,17)&&!draft.dirty()){super.onClose();Album.capture(false);}
        else if(inside(x,y,80,311,56,17)&&picked!=null)picked=new Crop(picked.photo());
        else if(inside(x,y,139,311,66,17)&&!draft.dirty())onClose();
        else if(inside(x,y,350,10,65,17)){scenes=!scenes;picked=null;}
        else if(inside(x,y,418,10,67,17)&&draft.ready)play=new AlbumPreview();
        else if(inside(x,y,X,315,54,17)){draft.undo();picked=null;}
        else if(inside(x,y,296,315,48,17))clear(selected);
        else if(inside(x,y,348,315,55,17))onClose();
        else if(inside(x,y,407,315,78,17))draft.save();
        else picked=null;
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy){
        if(pan&&picked!=null)picked=picked.adjust(dx/scale/174,dy/scale/174,1);
        if(drag!=null&&Math.abs(px(e.x())-sx)+Math.abs(py(e.y())-sy)>3)dragged=true;
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e){
        int x=px(e.x()),y=py(e.y()),i=hit(x,y);
        if(dragged&&drag!=null){
            if(dragIndex>=0)place(i,drag);
            else if(AlbumDraft.editable(i)&&dragSlot!=i){draft.change(i,drag,dragSlot);selected=i;scenes=false;}
            else if(inside(x,y,17,245,190,55))clear(dragSlot);
        }
        pan=dragged=false;drag=null;dragIndex=-1;dragSlot=0;
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(keys!=null||discard>=0||askClose||confirmRemove||play!=null||draft.saving)return true;
        if(picked!=null&&inside(px(x),py(y),24,43,174,174))picked=picked.adjust(0,0,Math.pow(1.15,dy));
        else if(inside(px(x),py(y),14,240,194,65))page=Math.clamp(page-(int)Math.signum(dy),0,Math.max(0,(draft.shelf.size()-1)/5));
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e){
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

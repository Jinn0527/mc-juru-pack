package kr.jurumarble.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.List;

/** M · local controls and this connection's last twelve public results. */
public final class GlassMenu extends Screen {
    private static final int W=270, H=228, GAP=24, ROW=60;
    private static final int WHITE=0xFFFBFAFF, FAINT=0xFFCDCFE2, HONEY=0xFFFFD698, MINT=0xFF9CEAD4;
    private static final String[] TABS={"화면","연출","최근 기록"};
    private static final String[][] NAMES={
        {"화면 효과","채팅 미리보기","채팅 글자","순위표 위치","순위 애니메이션","프레임 비교 시작"},
        {"차례별 행동 안내","결과 카드","우승 카메라","움직임 줄이기"}
    };
    private static final String[][] TIPS={
        {"채팅과 순위표에 적용할 스타일을 골라요.","새 메시지가 올 때만 잠깐 보여요.","채팅 글자의 크기를 바꿔요.",
         "순위표를 화면 왼쪽이나 오른쪽에 둬요.","순위가 바뀔 때 줄의 이동 효과를 조절해요.","측정하는 동안 같은 곳을 바라보세요."},
        {"내 차례와 다음 차례에 할 일을 알려줘요.","주사위와 게임 결과의 표시 크기를 바꿔요.",
         "우승 세리머니에서 5초 동안 정면을 비춰요.","우승 카메라·흔들림·순위 이동을 줄여요."}
    };
    private int tab, focus, page;
    private boolean failed;
    private List<MomentLog.Entry> recent=List.of();

    public GlassMenu() { super(Component.literal("화면과 연출")); }
    @Override public boolean isPauseScreen() { return false; }
    private int left(){return (width-W)/2;}
    private int top(){return (height-H)/2;}
    private int count(){return tab==2?0:NAMES[tab].length;}
    private int pages(){return Math.max(1,(recent.size()+3)/4);}
    private void switchTab(int next) {
        tab=Math.floorMod(next,3); focus=page=0;
        if (tab==2) recent=MomentHud.log.snapshot();
    }
    private int hit(double x,double y) {
        double t=y-top()-ROW;
        if (x<left()+12 || x>=left()+W-12 || t<0 || t>=count()*GAP || t%GAP>=21) return -1;
        return (int)(t/GAP);
    }
    private static String toggle(boolean on){return on?"켬":"끔";}
    private String value(int i) {
        if (tab==0) return switch(i) {
            case 0 -> GlassHud.NAMES[GlassHud.mode];
            case 1 -> GlassHud.shortChat?"최근 1개":"최근 3개";
            case 2 -> GlassHud.large?"크게":"기본";
            case 3 -> GlassHud.mirror?"왼쪽":"오른쪽";
            case 4 -> GlassHud.reduceMotion?"동작 제한 중":toggle(!GlassHud.still);
            default -> "약 45초";
        };
        return switch(i){
            case 0 -> toggle(GlassHud.turnHelp);
            case 1 -> GlassHud.compact?"작게":"기본";
            case 2 -> GlassHud.reduceMotion?"동작 제한 중":toggle(GlassHud.victoryCamera);
            default -> toggle(GlassHud.reduceMotion);
        };
    }
    private boolean limited(int i){return GlassHud.reduceMotion && (tab==0 && i==4 || tab==1 && i==2);}
    private void select(int i) {
        focus=i;
        if (limited(i)) return;
        if (tab==0) switch (i) {
            case 0 -> GlassHud.mode((GlassHud.mode+1)%3);
            case 1 -> GlassHud.shortChat=!GlassHud.shortChat;
            case 2 -> GlassHud.large=!GlassHud.large;
            case 3 -> GlassHud.mirror=!GlassHud.mirror;
            case 4 -> GlassHud.still=!GlassHud.still;
            case 5 -> { onClose(); GlassMeter.start(); return; }
        } else if (tab==1) switch(i) {
            case 0 -> GlassHud.turnHelp=!GlassHud.turnHelp;
            case 1 -> GlassHud.compact=!GlassHud.compact;
            case 2 -> GlassHud.victoryCamera=!GlassHud.victoryCamera;
            case 3 -> GlassHud.reduceMotion=!GlassHud.reduceMotion;
        }
        failed=!GlassHud.save();
    }
    private void centered(GuiGraphicsExtractor g,String text,int x,int y,int color) {
        g.text(font,text,x-font.width(text)/2,y,color,false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float partial) {
        g.fill(0,0,width,height,0x68050917);
        g.pose().pushMatrix();
        g.pose().translate((float)left(),(float)top());
        if (GlassHud.liquid()) ChatGlass.Pane.SETTINGS.draw(g,0,0,W,H,255);
        else GlassHud.card(g,0,0,W,H);
        GlassHud.surface(g,0,0,W,H,0x55121829);
        g.text(font,"화면과 연출",16,13,WHITE,true);
        String status=failed?"저장 실패  ·  Esc 닫기":"자동 저장  ·  Esc 닫기";
        g.text(font,status,W-16-font.width(status),13,failed?0xFFFF948F:FAINT,false);
        GlassHud.surface(g,12,31,246,22,0x64080D1A);
        for(int i=0;i<3;i++) {
            if (i==tab) GlassHud.surface(g,14+i*82,33,78,18,0xEEE4D1B5);
            else if (my-top()>=31 && my-top()<53 && mx-left()>=12+i*82 && mx-left()<94+i*82)
                GlassHud.surface(g,14+i*82,33,78,18,0x21FFFFFF);
            centered(g,TABS[i],53+i*82,38,i==tab?0xFF231D19:WHITE);
        }
        if (tab==2) history(g);
        else {
            for(int i=0;i<count();i++) {
                int y=ROW+i*GAP;
                GlassHud.surface(g,12,y,246,21,i==focus?0x494B8DA9:0x17FFFFFF);
                if (i==focus) g.fill(16,y+6,18,y+15,MINT);
                String value=value(i);
                g.text(font,NAMES[tab][i],24,y+6,limited(i)?FAINT:WHITE,false);
                g.text(font,value,W-22-font.width(value),y+6,limited(i)?FAINT:i==focus?MINT:HONEY,false);
            }
            if(tab==1) {
                g.fill(20,164,250,165,0x25FFFFFF);
                g.text(font,"결과를 놓쳤다면",22,174,HONEY,false);
                g.text(font,"최근 기록에서 이번 접속의 결과 12개를 볼 수 있어요.",22,188,FAINT,false);
            }
            String help=limited(focus)?"연출 탭에서 움직임 줄이기를 끄면 조절할 수 있어요.":TIPS[tab][focus];
            centered(g,MomentHud.fit(font,help,240),W/2,209,FAINT);
        }
        g.pose().popMatrix();
    }
    private void history(GuiGraphicsExtractor g) {
        if (recent.isEmpty()) {
            centered(g,"아직 이번 접속의 기록이 없어요.",W/2,113,WHITE);
            centered(g,"주사위와 칸 도착, 선정 종목, 우승 결과가 남아요.",W/2,132,FAINT);
        }
        for(int i=0;i<4 && page*4+i<recent.size();i++) {
            var e=recent.get(page*4+i);
            int y=ROW+i*34;
            GlassHud.surface(g,12,y,246,31,0x17FFFFFF);
            int c=0xFF000000|e.kind().color;
            g.text(font,e.kind().label,20,y+11,c,false);
            String detail=e.kind()==MomentLog.Kind.VOTE ? e.actor()+"  ·  "+e.detail() : e.detail();
            g.text(font,MomentHud.fit(font,e.headline(),175),70,y+(detail.isEmpty()?11:5),WHITE,false);
            if (!detail.isEmpty()) g.text(font,MomentHud.fit(font,detail,175),70,y+17,FAINT,false);
        }
        if(pages()>1) {
            for(int i=0;i<2;i++) {
                boolean can=i==0?page>0:page+1<pages();
                int x=i==0?12:196;
                GlassHud.surface(g,x,199,62,20,can?0x28FFFFFF:0x11000000);
                centered(g,i==0?"이전":"다음",x+31,205,can?WHITE:0xFF898C9B);
            }
            centered(g,(page+1)+"  /  "+pages(),W/2,205,HONEY);
        } else centered(g,"서버에서 나가면 기록은 지워져요.",W/2,206,FAINT);
    }

    @Override public void mouseMoved(double x,double y) {
        int i=hit(x,y); if(i>=0)focus=i;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if (e.button()!=InputConstants.MOUSE_BUTTON_LEFT) return false;
        double x=e.x()-left(),y=e.y()-top();
        if (x>=12 && x<258 && y>=31 && y<53) { switchTab((int)((x-12)/82)); return true; }
        if(tab==2 && y>=199 && y<219 && pages()>1) {
            if(x>=12 && x<74)page=Math.max(0,page-1);
            else if(x>=196 && x<258)page=Math.min(pages()-1,page+1);
            return true;
        }
        int n=hit(e.x(),e.y());
        if(n<0)return false;
        select(n);
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(tab!=2 || dy==0)return false;
        page=Math.clamp(page+(dy<0?1:-1),0,pages()-1);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        switch(e.key()) {
            case InputConstants.KEY_LEFT -> switchTab(tab-1);
            case InputConstants.KEY_RIGHT, InputConstants.KEY_TAB -> switchTab(tab+1);
            case InputConstants.KEY_UP, InputConstants.KEY_DOWN -> {
                int step=e.key()==InputConstants.KEY_DOWN ? 1 : -1;
                if (tab==2) page=Math.clamp(page+step,0,pages()-1);
                else focus=Math.floorMod(focus+step,count());
            }
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_SPACE -> { if(tab!=2) select(focus); }
            default -> { return super.keyPressed(e); }
        }
        return true;
    }
}

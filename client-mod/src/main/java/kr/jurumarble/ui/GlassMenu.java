package kr.jurumarble.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;

public final class GlassMenu extends Screen {
    private static final int ROWS = 6, ROW_WIDTH = 210, ROW_HEIGHT = 21, STRIDE = 24;
    private int focus;
    private boolean failed;
    public GlassMenu() { super(Component.literal("HUD 편집")); }
    @Override public boolean isPauseScreen() { return false; }
    private int left() { return width/2-ROW_WIDTH/2; }
    private int top() { return height/2-65; }
    private int hit(double x,double y) {
        double dx=x-left(), dy=y-top();
        if (dx<0 || dx>=ROW_WIDTH || dy<0 || dy>=ROWS*STRIDE || dy%STRIDE>=ROW_HEIGHT) return -1;
        return (int)(dy/STRIDE);
    }
    @Override public void mouseMoved(double x,double y) {
        int row=hit(x,y);
        if (row>=0) focus=row;
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float partial) {
        int l = left(), top = top();
        g.fill(0,0,width,height,0x65040815);
        GlassHud.card(g,l-10,top-36,230,202);
        g.text(font,"HUD 편집",l+4,top-24,0xffffdb9b,true);
        g.text(font,failed?"저장 실패":"자동 저장   Esc 닫기",l+205-font.width(failed?"저장 실패":"자동 저장   Esc 닫기"),top-24,0xffe7e6f1,true);
        String[] names = {"화면 효과","채팅 미리보기","채팅 글자","순위표 위치","순위 애니메이션","프레임 비교 시작"};
        String[] values = {GlassHud.NAMES[GlassHud.mode],GlassHud.shortChat?"최근 1개":"최근 3개",GlassHud.large?"크게":"기본",
                GlassHud.mirror?"왼쪽":"오른쪽",GlassHud.still?"끔":"켬","약 45초"};
        for(int i=0;i<ROWS;i++) {
            int ty=top+i*STRIDE;
            boolean selected=focus==i;
            int color=selected?0xff281e18:0xfffaf7ff;
            GlassHud.panel(g,l,ty,ROW_WIDTH,ROW_HEIGHT,selected?2:3,245);
            g.text(font,names[i],l+8,ty+6,color,false);
            g.text(font,values[i],l+202-font.width(values[i]),ty+6,selected?color:0xffffd99b,false);
        }
        g.text(font,"비교 중에는 같은 곳을 바라보세요",l+4,top+149,0xffe6e4f4,true);
    }
    private void select(int n) {
        focus=n;
        switch(n) {
            case 0 -> GlassHud.mode((GlassHud.mode+1)%3);
            case 1 -> GlassHud.shortChat=!GlassHud.shortChat;
            case 2 -> GlassHud.large=!GlassHud.large;
            case 3 -> GlassHud.mirror=!GlassHud.mirror;
            case 4 -> GlassHud.still=!GlassHud.still;
            case 5 -> { onClose(); GlassMeter.start(); return; }
        }
        failed=!GlassHud.save();
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        int n=hit(e.x(),e.y());
        if (n<0 || e.button()!=InputConstants.MOUSE_BUTTON_LEFT) return false;
        select(n);
        return true;
    }
    @Override public boolean keyPressed(KeyEvent e) {
        switch(e.key()) {
            case InputConstants.KEY_UP -> focus=(focus+ROWS-1)%ROWS;
            case InputConstants.KEY_DOWN, InputConstants.KEY_TAB -> focus=(focus+1)%ROWS;
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER, InputConstants.KEY_SPACE -> select(focus);
            default -> { return super.keyPressed(e); }
        }
        return true;
    }
}

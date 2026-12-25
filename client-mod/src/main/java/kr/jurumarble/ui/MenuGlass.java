package kr.jurumarble.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import static kr.jurumarble.ui.ChatGlass.Tint.*;

/** Skin the existing controls in place. Hit areas, narration and actions stay with Minecraft. */
public final class MenuGlass {
    private MenuGlass() {}
    private static final Component RESUME=Component.translatable("menu.returnToGame");
    private static final Component QUIT=CommonComponents.disconnectButtonLabel(true);
    private static final Component LEAVE=CommonComponents.disconnectButtonLabel(false);

    public static void pause(PauseScreen screen,GuiGraphicsExtractor g) {
        if(!GlassHud.liquid() || !screen.showsPauseMenu())return;
        int left=screen.width, right=0, top=screen.height, bottom=0;
        StringWidget title=null;
        for(var child:screen.children()){
            if(child instanceof StringWidget t && t.getMessage().equals(screen.getTitle()))title=t;
            if(!(child instanceof AbstractButton b) || !b.visible)continue;
            left=Math.min(left,b.getX());
            top=Math.min(top,b.getY());
            right=Math.max(right,b.getX()+b.getWidth());
            bottom=Math.max(bottom,b.getY()+b.getHeight());
        }
        if(right<=left || bottom<=top)return;
        int x=Math.max(0,left-12),y=Math.max(0,top-32);
        int w=Math.min(screen.width,right+12)-x,h=Math.min(screen.height,bottom+12)-y;
        ChatGlass.Pane.PAUSE.draw(g,x,y,w,h,255);
        if(title!=null && top-y>=21){
            title.setY((y+top-title.getHeight())/2);
            int lineY=title.getY()+title.getHeight()/2;
            g.fill(left+4,lineY,title.getX()-10,lineY+1,0x40ffffff);
            g.fill(title.getX()+title.getWidth()+10,lineY,right-4,lineY+1,0x40ffffff);
        }
    }
    public static boolean button(AbstractButton b,GuiGraphicsExtractor g){
        if(!GlassHud.liquid() || !(Minecraft.getInstance().gui.screen() instanceof PauseScreen screen)
                || !screen.showsPauseMenu() || !screen.children().contains(b))return false;
        var tint=!b.active?MIST:b.isHoveredOrFocused()?HOVER:
            b.getMessage().equals(RESUME)?TURN:(b.getMessage().equals(QUIT) || b.getMessage().equals(LEAVE))?ROSE:TILE;
        ChatGlass.lens(g,b.getX(),b.getY(),b.getWidth(),b.getHeight(),tint);
        return true;
    }
}

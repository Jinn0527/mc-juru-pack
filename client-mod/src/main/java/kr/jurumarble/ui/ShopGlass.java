package kr.jurumarble.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import static kr.jurumarble.ui.ChatGlass.Tint.*;

/** Maps the server's shop sprite roles to glass surfaces. Keep the original item art. */
final class ShopGlass {
    private ShopGlass(){}
    static final int TEXT=0xfff9f8ff, SOFT=0xffe1e4f8;
    static int ink(int c){
        return switch(c){
            case 0xff603719 -> TEXT;
            case 0xff785233 -> SOFT;
            case 0xff325d1a -> 0xffa5ffdc;
            case 0xff8e3330,0xff621932 -> 0xffffbdcc;
            case 0xff59379a -> 0xffe3ccff;
            default -> c;
        };
    }
    static void plate(GuiGraphicsExtractor g,int w,int h,boolean confirm){
        if(confirm)ChatGlass.Pane.SHOP.draw(g,68,48,248,144,255);
        else ChatGlass.Pane.SHOP.draw(g,1,-5,w-2,h+10,255);
    }
    static boolean sprite(GuiGraphicsExtractor g,String sprite,int x,int y,int w,int h){
        if(!sprite.startsWith("jurumarble:ui2/"))return false;
        String role=sprite.substring(sprite.lastIndexOf('/')+1);
        var tint=switch(role){
            case "panel" -> w==104?MIST:WELL;
            case "slot" -> TILE;
            case "pill" -> HONEY;
            case "tag_ok" -> MINT;
            case "tag_lock" -> ROSE;
            case "track" -> WELL;
            case "thumb" -> TURN;
            case "thumb_hover" -> BUTTON;
            case "title" -> LILAC;
            default -> null;
        };
        if(tint==null)return false;
        if(!role.equals("panel") || w!=248)ChatGlass.lens(g,x,y,w,h,tint);
        return true;
    }
    static int button(GuiGraphicsExtractor g,String sprite,int x,int y,int w,int h,boolean hover,boolean off){
        String role=sprite.substring(sprite.lastIndexOf('/')+1);
        boolean primary=role.equals("btn") || role.equals("tab_sel");
        boolean selected=role.equals("slot_sel");
        var tint=off?MIST:primary?BUTTON:selected?TURN:hover?HOVER:switch(role){
            case "btn_pink" -> ROSE;
            case "slot_lock" -> MIST;
            default -> TILE;
        };
        ChatGlass.lens(g,x,y,w,h,tint);
        if(hover && !off && (primary || selected))ChatGlass.inset(g,x,y,w,h,255);
        if(role.startsWith("rot_")){
            int cx=x+w/2,cy=y+h/2;
            if(role.equals("rot_o")){
                g.outline(cx-3,cy-3,7,7,TEXT);
                g.fill(cx,cy,cx+1,cy+1,TEXT);
            }else{
                int sign=role.equals("rot_l")?-1:1;
                for(int i=-3;i<=3;i++){
                    int px=cx+sign*(1-Math.abs(i));
                    g.fill(px,cy+i,px+2,cy+i+1,TEXT);
                }
            }
        }
        return off?0xffbdbdd0:primary?0xff342339:role.equals("btn_pink")?0xffffd3de:TEXT;
    }
}

package kr.jurumarble.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import static kr.jurumarble.ui.ChatGlass.Tint.*;
import static kr.jurumarble.ui.MenuGlass.paint;

/** The shop shares its button finishes, icons and character lighting with the pause menu. */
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
    static void plate(GuiGraphicsExtractor g,int w,int h,boolean confirm,boolean edit){
        if(confirm){
            ChatGlass.Pane.SHOP.draw(g,68,48,248,144,255);
        }else if(w==ShopLayout.WIDTH){
            ChatGlass.Pane.SHOP.draw(g,0,0,w,h,255);
            paint(g,6,10,10,140,h-20,0);
            paint(g,16,162,10,21,21,0);
            paint(g,7,162,41,254,28,0);
        }else{
            ChatGlass.Pane.SHOP.draw(g,1,-5,w-2,h+10,255);
            if(edit){
                paint(g,11,12,6,20,20,0);
                paint(g,6,82,34,194,193,1);
            }
        }
    }
    static boolean sprite(GuiGraphicsExtractor g,String sprite,int x,int y,int w,int h){
        if(!sprite.startsWith("jurumarble:ui2/"))return false;
        String role=sprite.substring(sprite.lastIndexOf('/')+1);
        switch(role){
            case "shop_check" -> {paint(g,21,x,y,w,h,0);return true;}
            case "shop_lock" -> {paint(g,20,x,y,w,h,0);return true;}
            case "track" -> {paint(g,7,x,y,w,h,0);return true;}
        }
        var tint=switch(role){
            case "panel" -> w==104?MIST:WELL;
            case "slot" -> TILE;
            case "pill" -> HONEY;
            case "tag_ok" -> MINT;
            case "tag_lock" -> ROSE;
            case "thumb" -> TURN;
            case "thumb_hover" -> BUTTON;
            case "title" -> LILAC;
            default -> null;
        };
        if(tint==null)return false;
        if(!role.equals("panel") || w!=248)ChatGlass.lens(g,x,y,w,h,tint);
        return true;
    }
    static int button(GuiGraphicsExtractor g,String id,String sprite,int x,int y,int w,int h,boolean hover,boolean off,boolean focus){
        String role=sprite.substring(sprite.lastIndexOf('/')+1);
        int state=off?3:focus?2:hover?1:0;
        if(id.startsWith("tab:")){
            boolean active=role.equals("tab_sel");
            if(active || state!=0)paint(g,active?9:3,x,y,w,h,state);
            return active?0xff39263b:SOFT;
        }
        if(role.startsWith("slot")){
            paint(g,8,x,y,w,h,state+(role.equals("slot_sel")?4:0));
            return TEXT;
        }
        boolean primary=role.equals("btn");
        boolean remove=role.equals("btn_pink");
        paint(g,primary?2:remove?4:3,x,y,w,h,state);
        if(role.startsWith("rot_")){
            int icon=role.equals("rot_l")?17:role.equals("rot_r")?19:18;
            paint(g,icon,x+w/2-7,y+h/2-7,14,14,state);
        }
        return off?0xffbdbdd0:primary?0xff342339:remove?0xffffd3de:TEXT;
    }
}

package kr.jurumarble.ui;

import com.google.gson.JsonObject;
import kr.jurumarble.ui.MomentLog.Entry;
import kr.jurumarble.ui.MomentLog.Kind;
import kr.jurumarble.ui.mafia.Cine;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;

/** A single timed lower third. Another result replaces it, never queues across turns. */
final class MomentHud {
    static final MomentLog log = new MomentLog();
    private static Entry measured;
    private static Identifier face;
    private static String title, caption, detail;
    private static int width, previousMax, generation;
    private static boolean small;
    static long now() { return System.nanoTime()/1_000_000L; }
    static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((h,mc)->mc.execute(()->{
            log.clear(); measured=null; face=null; VictoryView.clear();
        }));
        HudElementRegistry.addLast(Identifier.parse("jurumarble:results"), (g,dt)->draw(g));
    }

    static void receive(JsonObject packet) {
        Entry e=log.receive(packet,now());
        if (e!=null && e==log.current) VictoryView.start(e);
    }

    static String fit(Font f,String s,int w) {
        if (f.width(s)<=w) return s;
        return f.plainSubstrByWidth(s,Math.max(0,w-f.width("…")))+"…";
    }

    private static void measure(Minecraft mc, Entry e, int max, boolean compact) {
        if (e==measured && max==previousMax && compact==small && generation==GlassText.generation) return;
        measured=e; previousMax=max; small=compact; generation=GlassText.generation;
        boolean roll=e.kind()==Kind.ROLL;
        var info=mc.getConnection()==null || e.id()==null ? null : mc.getConnection().getPlayerInfo(e.id());
        face=e.id()==null || roll ? null : (info==null ? DefaultPlayerSkin.get(e.id()) : info.getSkin()).body().texturePath();
        int pad=face!=null || roll ? 52 : 28;
        int available=max-pad;
        Font f=mc.font;
        int factor=compact ? 1 : 2;
        caption=fit(f,e.caption(),available);
        title=fit(f,roll ? "주사위  "+e.title() : e.title(),available/factor);
        String desc=switch(e.kind()){
            case LAND, VOTE, FINISH -> e.detail();
            case CHAMPION -> mc.player.getUUID().equals(e.id()) ? "B 키로 이모트" : "";
            default -> "";
        };
        detail=fit(f,desc,available);
        width=Math.min(max,Math.max(roll ? 122 : 146, pad + Math.max(f.width(title)*factor,Math.max(f.width(caption),f.width(detail)))));
    }

    private static void draw(GuiGraphicsExtractor g) {
        Entry e=log.current;
        if (e==null) return;
        long age=now()-e.at();
        if (age>=e.kind().ms) { log.current=null; return; }
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.gui.screen()!=null || mc.gui.hud.isHidden() || Cine.filming() || SanctuarySky.scriptedCamera() || !MemoryScene.canCapture()) return;
        boolean still=GlassHud.reduceMotion;
        int a=MomentLog.opacity(age,e.kind().ms,still);
        if (a<6) return;
        boolean compact=GlassHud.compact || g.guiHeight()<302 || g.guiWidth()<470 || e.kind()==Kind.ROLL;
        measure(mc,e,Math.min(296,g.guiWidth()-24),compact);
        int h=compact ? 35 : 47;
        if (!detail.isEmpty()) h+=13;
        float slide=still ? 0 : (float)(9*Math.pow(1-Math.min(1,age/340.0),3));
        int bottom=Math.min(g.guiHeight()-57,Math.round(g.guiHeight()*.82f));
        int x=(g.guiWidth()-width)/2, y=bottom-h;
        g.nextStratum();
        g.pose().pushMatrix();
        g.pose().translate(x,y+slide);
        int accent=(a<<24)|e.kind().color;
        if (GlassHud.liquid()) ChatGlass.Pane.RESULT.draw(g,0,0,width,h,a);
        else GlassHud.panel(g,0,0,width,h,0,a);
        int left=13;
        if (face!=null || e.face()>0) {
            int d=compact?20:26, iy=(h-d)/2;
            if (face!=null) {
                GlassHud.surface(g,9,iy-1,d+2,d+2,accent);
                ChatGlass.head(g,face,10,iy,d,a);
            } else die(g,10,iy,e.face(),accent,a);
            left=10+d+8;
        }
        Font f=mc.font;
        g.text(f,caption,left,7,accent,true);
        int scale=compact ? 1 : 2;
        g.pose().pushMatrix();
        g.pose().translate((float)left,compact?20f:19f);
        g.pose().scale((float)scale,(float)scale);
        g.text(f,title,0,0,(a<<24)|0xFFFDF6,true);
        g.pose().popMatrix();
        if (!detail.isEmpty()) g.text(f,detail,left,h-15,(a<<24)|0xEFEEF7,true);
        if (e.kind().medal() && !compact) {
            float opening=still ? 1 : Math.min(1,age/520f);
            int reach=Math.round((width-32)*opening/2f);
            g.fill(width/2-reach,0,width/2+reach,1,accent);
            if (!still) for (int i=0;i<10;i++) {
                double t=(age/1800.0+i*.37)%1;
                int b=(int)(a*Math.sin(t*Math.PI));
                int sx=(i%2==0?-1:width)+(i%2==0?-1:1)*(4+i%4*4);
                int sy=(int)((1-t)*(h+15))-7;
                if (b>6) {
                    g.fill(sx-1,sy,sx+2,sy+1,(b<<24)|0xFFE1AA);
                    g.fill(sx,sy-2,sx+1,sy+3,(b<<24)|0xFFF6DC);
                }
            }
        }
        g.pose().popMatrix();
    }

    private static void die(GuiGraphicsExtractor g,int x,int y,int value,int accent,int alpha) {
        GlassHud.surface(g,x,y,20,20,accent);
        for (int j=0;j<3;j++) for (int i=0;i<3;i++) {
            boolean on=i==1 ? (j==1 && value%2==1)
                    : j==1 ? value==6 : i==j ? value>=2 : value>=4;
            if (on) g.fill(x+4+i*5,y+4+j*5,x+7+i*5,y+7+j*5,(alpha<<24)|0x182739);
        }
    }
}

package kr.jurumarble.ui;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.Identifier;

/** Server order includes the distance tie-break. Never predict a shot during the replay. */
final class ArcheryHud {
    private static final Gson JSON = new Gson();
    private static final int WHITE=0xfff8f9ff, MUTED=0xffd0d9eb, GOLD=0xffffda91, BLUE=0xffa5ddff;
    private static final int COL=206, STEP=19;
    record Row(UUID id,String name,int total,List<String> shots) {}
    record Table(String mode,int seconds,double wind,int round,int arrows,UUID shooter,UUID next,List<Row> rows) {
        Row find(UUID id) {
            for (var row:rows) if (row.id.equals(id)) return row;
            return null;
        }
    }
    private static Table table, previous;
    private static Row shooter,next;
    private static String timer, wind, round, result;
    private static long changed, received;
    private static boolean flying;

    static void init() {
        HudElementRegistry.addLast(Identifier.parse("jurumarble:archery"), (g,dt)->draw(g));
        ClientPlayConnectionEvents.DISCONNECT.register((h,c)->clear());
    }

    private static void clear() {
        table=previous=null;
        shooter=next=null;
        flying=false;
    }

    static void set(JsonObject msg) {
        received=System.currentTimeMillis();
        switch(msg.get("mode").getAsString()) {
            case "off" -> clear();
            case "flight" -> flying=true;
            case "clock" -> timer=msg.get("seconds").getAsInt()+"초";
            case "aim","board" -> {
                Table s=JSON.fromJson(msg,Table.class);
                previous=table;
                table=s;
                flying=false;
                changed=received;
                timer=s.seconds+"초";
                round=s.round+" / "+s.arrows+"발";
                wind=s.wind==0?"바람 없음":String.format(Locale.ROOT,"%s %.1f m/s",s.wind>0?"←":"→",Math.abs(s.wind));
                shooter=s.find(s.shooter);
                next=s.find(s.next);
                result="";
                if(shooter!=null) {
                    String hit=shooter.shots.get(s.round-1);
                    result=switch(hit) {
                        case "-" -> "";
                        case "X" -> "X-TEN";
                        case "M" -> "M";
                        case "10" -> "PERFECT 10";
                        default -> hit+"점";
                    };
                }
            }
        }
    }

    static boolean active() {
        if(table!=null && System.currentTimeMillis()-received>90000) clear();
        return table!=null;
    }

    private static void text(GuiGraphicsExtractor g,String value,int x,int y,int color) {
        g.text(Minecraft.getInstance().font,value,x,y,color,false);
    }
    private static void center(GuiGraphicsExtractor g,String value,int x,int y,int color) {
        text(g,value,x-Minecraft.getInstance().font.width(value)/2,y,color);
    }
    private static void face(GuiGraphicsExtractor g,Row r,int x,int y) {
        var connection=Minecraft.getInstance().getConnection();
        var info=connection==null?null:connection.getPlayerInfo(r.id);
        var skin=info==null?DefaultPlayerSkin.get(r.id):info.getSkin();
        ChatGlass.head(g,skin.body().texturePath(),x,y,12,255);
    }
    private static void draw(GuiGraphicsExtractor g) {
        if(!active() || flying || GlassHud.hideOverlays() || Minecraft.getInstance().player==null) return;
        Table s=table;
        boolean aim="aim".equals(s.mode) && shooter!=null;
        int n=s.rows.size(), columns=n>4?2:1, count=(n+columns-1)/columns;
        int w=aim?274:16+COL*columns, h=aim?30:48+count*STEP;
        float scale=Math.min(1f,Math.min((g.guiWidth()-10f)/w,(g.guiHeight()*.43f-7)/h));
        if(scale<=0)return;
        g.pose().pushMatrix();
        g.pose().translate(Math.round((g.guiWidth()-w*scale)/2f),6);
        g.pose().scale(scale,scale);
        if(GlassHud.liquid()) ChatGlass.Pane.ARCHERY.draw(g,0,0,w,h,255);
        else GlassHud.card(g,0,0,w,h);
        if(aim) {
            face(g,shooter,10,9);
            text(g,Minecraft.getInstance().font.plainSubstrByWidth(shooter.name,87),27,11,WHITE);
            center(g,round,133,11,MUTED);
            center(g,shooter.total+"점",166,11,GOLD);
            center(g,wind,211,11,BLUE);
            center(g,timer,254,11,timer.length()==2?GOLD:WHITE);
            for(int x=115;x<=240;x+=125) g.fill(x,9,x+1,21,0x45ffffff);
        } else standings(g,s,w,count,columns);
        g.pose().popMatrix();
    }

    private static void standings(GuiGraphicsExtractor g,Table s,int w,int count,int columns) {
        long age=System.currentTimeMillis()-changed;
        text(g,"올림픽 양궁",12,10,WHITE);
        GlassHud.surface(g,71,6,42,16,0x66202a3a);
        center(g,round,92,10,GOLD);
        if(!result.isEmpty()) {
            String hit=(columns==2?"방금 기록   "+shooter.name+"   ":"")+result;
            text(g,hit,w-12-Minecraft.getInstance().font.width(hit),10,GOLD);
        }
        g.fill(10,25,w-10,26,0x35ffffff);
        if(columns==2)g.fill(w/2,30,w/2+1,42+STEP*count,0x30ffffff);
        for(int col=0;col<columns;col++) {
            int x=8+col*COL;
            center(g,"#",x+11,32,MUTED);
            text(g,"선수",x+23,32,MUTED);
            for(int k=0;k<s.arrows;k++) center(g,(k+1)+"발",x+172-21*(s.arrows-1-k),32,k+1==s.round?GOLD:MUTED);
            center(g,"합계",x+193,32,MUTED);
        }
        for(int i=0;i<s.rows.size();i++) {
            Row r=s.rows.get(i);
            int x=8+i/count*COL,y=43+i%count*STEP;
            if(!GlassHud.still && previous!=null && age<240 && previous.rows.size()==s.rows.size()) {
                int old=previous.rows.indexOf(previous.find(r.id));
                if(old>=0 && old/count==i/count) y+=Math.round((old-i)*STEP*(1-age/240f)*(1-age/240f));
            }
            boolean current=r==shooter;
            if(current) {
                GlassHud.surface(g,x+2,y,COL-4,18,0x99dfaa58);
                GlassHud.surface(g,x+3,y+1,COL-6,16,0xb0533a21);
            } else if(i%count%2==1) GlassHud.panel(g,x+2,y,COL-4,18,3,115);
            center(g,String.valueOf(i+1),x+11,y+5,i<3?GOLD:MUTED);
            face(g,r,x+21,y+3);
            text(g,Minecraft.getInstance().font.plainSubstrByWidth(r.name,84),x+37,y+5,current?GOLD:WHITE);
            for(int k=0;k<s.arrows;k++) {
                String shot=r.shots.get(k);
                int cx=x+172-21*(s.arrows-1-k);
                boolean xten=shot.equals("X");
                if(xten) {
                    if(current && k+1==s.round && age<550 && !GlassHud.still)
                        GlassHud.surface(g,cx-9,y,18,18,0x66ffce57);
                    GlassHud.panel(g,cx-7,y+2,14,14,2,255);
                }
                center(g,shot,cx,y+5,switch(shot) {
                    case "X" -> 0xff432604;
                    case "10","9" -> GOLD;
                    case "8","7" -> 0xffffa7a4;
                    case "6","5" -> BLUE;
                    default -> MUTED;
                });
            }
            center(g,String.valueOf(r.total),x+193,y+5,current?GOLD:WHITE);
        }
        if(next!=null && s.rows.size()<columns*count) {
            int x=w-COL,y=43+(count-1)*STEP;
            text(g,"다음 사수",x+18,y+5,GOLD);
            face(g,next,x+69,y+3);
            text(g,next.name,x+87,y+5,WHITE);
        }
    }
}

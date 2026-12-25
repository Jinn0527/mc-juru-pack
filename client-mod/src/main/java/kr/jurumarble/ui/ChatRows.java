package kr.jurumarble.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.world.entity.player.ChatVisiblity;
import java.util.Locale;
import java.util.regex.Pattern;

/** Cache display runs for visible lines. The original components, signatures and chat log stay intact. */
public final class ChatRows {
    private static final Pattern PREFIX = Pattern.compile("^(?:[^<>]{1,32} )?<([A-Za-z0-9_]{1,16})> ");
    private static final int[] PASTELS = {0xffc4e2,0xccd5ff,0xb7ffef,0xffe4a9,0xbce7ff,0xe7cdff};
    private record Row(PlayerInfo player, FormattedCharSequence text) {}
    private static final IdentityHashMap<GuiMessage.Line, Row> cache = new IdentityHashMap<>();

    public static boolean focused() {
        if (!GlassHud.active()) return false;
        var mc = Minecraft.getInstance();
        return mc.gui.screen() instanceof ChatScreen && mc.options.chatVisibility().get()!=ChatVisiblity.HIDDEN
                && mc.gui.chatListener().queueSize()==0;
    }

    private static int pastel(String name) {
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "seol9" -> PASTELS[0];
            case "kimkc35" -> PASTELS[1];
            case "coxcola4" -> PASTELS[2];
            case "s0nn3t" -> PASTELS[3];
            default -> PASTELS[Math.floorMod(name.hashCode(),PASTELS.length)];
        };
    }

    private static Row decorate(GuiMessage.Line line) {
        var mc=Minecraft.getInstance();
        var matcher=PREFIX.matcher(line.parent().content().getString());
        if (mc.getConnection()!=null && matcher.find()) {
            String name=matcher.group(1);
            var player=mc.getConnection().getPlayerInfo(name);
            if (player!=null) {
                int start=matcher.start(1), end=matcher.end(1), color=pastel(name);
                // Match against the rendered line too, so a continuation or a reordered
                // bidirectional run cannot accidentally have its first characters removed.
                var visible=new StringBuilder();
                line.content().accept((i,s,c)->{visible.appendCodePoint(c);return true;});
                if (visible.toString().startsWith(matcher.group())) {
                    var parts=new ArrayList<FormattedCharSequence>();
                    int[] offset={0};
                    line.content().accept((i,style,c)->{
                        int pos=offset[0];
                        offset[0]+=Character.charCount(c);
                        if (pos!=start-1 && pos!=end) {
                            var run=pos>=start && pos<end ? style.withColor(color) : style;
                            parts.add(FormattedCharSequence.codepoint(c,run));
                        }
                        return true;
                    });
                    return new Row(player,FormattedCharSequence.composite(parts));
                }
            }
        }
        return new Row(null,line.content());
    }
    private static Row row(GuiMessage.Line line) {
        if (cache.size()>=128) clear();
        return cache.computeIfAbsent(line,ChatRows::decorate);
    }
    public static FormattedCharSequence styled(GuiMessage.Line line) { return row(line).text; }
    public static void clear() { cache.clear(); }

    public static void portraits(GuiGraphicsExtractor g,List<GuiMessage.Line> lines,int first,int count,int spacing,float scale) {
        int bottom=(int)((g.guiHeight()-40)/scale);
        int size=Math.min(15,spacing-3);
        int alpha=(int)(255*(0.1+0.9*Minecraft.getInstance().options.chatOpacity().get()));
        g.pose().pushMatrix();
        g.pose().scale(scale,scale);
        for(int i=0;i<count;i++) {
            var item=row(lines.get(first+i));
            if (item.player!=null) ChatGlass.head(g,item.player.getSkin().body().texturePath(),
                    Math.round(15/scale),bottom-(i+1)*spacing+(spacing-size)/2,size,alpha);
        }
        g.pose().popMatrix();
    }

    public static boolean draw(GuiGraphicsExtractor g, Font font, List<GuiMessage.Line> history, int tick, int count, float chatScale) {
        var mc=Minecraft.getInstance();
        int sw=g.guiWidth(), sh=g.guiHeight();
        int w=GlassHud.chatWidth(sw);
        float scale=chatScale*(GlassHud.large ? 1.25f : 1f);
        scale=Math.min(scale,(sw-16f)/w);
        int rowH=23, footer=25, h=count*rowH+footer+(count>0?15:12);
        int width=Math.round(w*scale), height=Math.round(h*scale);
        int x=GlassHud.mirror ? sw-9-width : 9;
        int y=sh-height-(width+10 < sw/2-96 ? 9 : mc.player!=null && mc.player.isCreative()?54:73);
        if (y<3 || width<1 || height<1) return false;
        int alpha=(int)(255*(0.1+0.9*mc.options.chatOpacity().get()));
        ChatGlass.background(g,x,y,width,height,alpha);
        g.pose().pushMatrix();
        g.pose().translate(x,y);
        g.pose().scale(scale,scale);
        int white=(alpha<<24)|0xf7f6ff;
        for (int i=0;i<count;i++) {
            var line=history.get(i);
            var item=row(line);
            int top=9+(count-i-1)*rowH;
            int a=alpha*Math.clamp(200-tick+line.addedTime(),0,20)/20;
            if (a<4) continue;
            int color=(a<<24)|0xffffff;
            if (item.player!=null) {
                ChatGlass.head(g,item.player.getSkin().body().texturePath(),10,top,16,a);
                g.text(font,item.text,31,top+4,color,false);
            } else {
                g.text(font,item.text,11,top+4,color,true);
            }
            if (line.tag()!=null) g.fill(6,top+4,7,top+12,(a<<24)|(line.tag().indicatorColor()&0xffffff));
        }
        int fy=h-footer-6;
        ChatGlass.inset(g,7,fy,w-14,footer,alpha);
        ChatGlass.icon(g,15,fy+7,alpha);
        g.text(font,"채팅하기",31,fy+9,white,false);
        var key=mc.options.keyChat;
        if (!key.isUnbound()) {
            Component label=key.getTranslatedKeyMessage();
            int tw=font.width(label), kw=Math.max(14,tw+7);
            if (kw<w-95) {
                ChatGlass.key(g,w-16-kw,fy+5,kw,alpha);
                g.text(font,label,w-16-kw+(kw-tw)/2,fy+8,white,false);
            }
        }
        g.pose().popMatrix();
        return true;
    }
}

package kr.jurumarble.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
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

    static int pastel(String name) {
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
                // Vanilla drops the separator space if the first word wraps after the name.
                if (visible.toString().startsWith(matcher.group().stripTrailing())) {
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
    public static void clear() { cache.clear(); layout=null; }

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

    // Match ChatComponent.AlphaCalculator.timeBased (26.3), including the quadratic fade.
    private static int opacity(int alpha, int age) {
        float remaining = Math.clamp((200 - age) / 20f, 0f, 1f);
        return (int)(alpha * remaining * remaining);
    }

    private static Layout layout;
    private record Layout(int limit,int available,int height,int count,boolean compact,boolean expired,boolean continues,GuiMessage.Line[] lines) {
        boolean matches(List<GuiMessage.Line> history,int max,int room,int tick,int alpha) {
            if (limit!=max || available!=room || compact!=GlassHud.shortChat || count==0) return false;
            // Include the first excluded line: it can change an oversized message boundary.
            for (int i=0;i<lines.length;i++) if (lines[i]!=history.get(i)) return false;
            if (opacity(alpha,tick-lines[count-1].addedTime())<4 || continues!=wraps(history,limit)) return false;
            return count==limit || expired==(opacity(alpha,tick-lines[count].addedTime())<4);
        }
    }

    private static boolean wraps(List<GuiMessage.Line> history,int limit) {
        return limit<history.size() && history.get(limit).parent()==history.get(limit-1).parent();
    }

    private static Layout arrange(List<GuiMessage.Line> history,int limit,int available,int tick,int alpha) {
        // Vanilla stores newest lines first. Keep wrapped lines with their parent,
        // using compact leading within a message and one portrait per sender.
        int count=0, messages=0, h=12;
        while (count<limit) {
            var line=history.get(count);
            if (opacity(alpha,tick-line.addedTime())<4) break;
            int end=count+1;
            while (end<limit && history.get(end).parent()==line.parent()) end++;
            int block=21+12*(end-count-1);
            if (h+block>available || (end==limit && end<history.size() && history.get(end).parent()==line.parent())) {
                // Keep the newest lines of an oversized message. T always opens the entire log.
                if (count==0 && available>=h+21) {
                    count=Math.min(end,1+(available-h-21)/12);
                    h+=21+12*(count-1);
                }
                break;
            }
            h+=block;
            count=end;
            if (++messages >= (GlassHud.shortChat ? 1 : 3)) break;
        }
        return new Layout(limit,available,h,count,GlassHud.shortChat,
                count<limit && opacity(alpha,tick-history.get(count).addedTime())<4,
                wraps(history,limit),history.subList(0,Math.min(limit,count+1)).toArray(GuiMessage.Line[]::new));
    }

    public static void draw(GuiGraphicsExtractor g, Font font, List<GuiMessage.Line> history, int tick, int pageLines, float chatScale) {
        if (history.isEmpty() || pageLines <= 0) return;
        var mc=Minecraft.getInstance();
        int alpha=(int)(255*(0.1+0.9*mc.options.chatOpacity().get()));
        int panelAlpha=opacity(alpha,tick-history.getFirst().addedTime());
        if (panelAlpha<4) return;
        int sw=g.guiWidth(), sh=g.guiHeight();
        int w=GlassHud.chatWidth(sw);
        float scale=Math.min(chatScale*(GlassHud.large ? 1.25f : 1f),(sw-18f)/w);
        int width=Math.round(w*scale);
        if (width<1) return;
        int bottom=sh-(width+10 < sw/2-96 ? 9 : mc.player!=null && mc.player.isCreative()?54:73);
        int available=(int)((bottom-4)/scale);
        int limit=Math.min(pageLines,history.size());
        if (layout==null || !layout.matches(history,limit,available,tick,alpha))
            layout=arrange(history,limit,available,tick,alpha);
        int count=layout.count,h=layout.height;
        if (count==0) return;
        int x=GlassHud.mirror ? sw-9-width : 9;
        int y=bottom-Math.round(h*scale);
        ChatGlass.background(g,x,y,width,bottom-y,panelAlpha);
        g.pose().pushMatrix();
        g.pose().translate(x,y);
        g.pose().scale(scale,scale);
        int top=6;
        for (int i=count-1;i>=0;i--) {
            var line=history.get(i);
            var item=row(line);
            int a=opacity(alpha,tick-line.addedTime());
            int color=(a<<24)|0xf7f6ff;
            if (item.player!=null) {
                ChatGlass.head(g,item.player.getSkin().body().texturePath(),10,top+3,15,a);
            }
            g.text(font,item.text,31,top+6,color,item.player==null);
            if (line.tag()!=null) g.fill(6,top+6,7,top+14,(a<<24)|(line.tag().indicatorColor()&0xffffff));
            top+=i>0 && history.get(i-1).parent()==line.parent() ? 12 : 21;
        }
        g.pose().popMatrix();
    }
}

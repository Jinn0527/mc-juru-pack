package kr.jurumarble.ui;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;

/** Render-thread only. Never retain chat history, screen objects or GPU handles here. */
final class GlassText {
    private static final int LIMIT=512;
    private static final Map<String,Map<String,Component>> labels=new HashMap<>();
    private static final Map<Component,Integer> widths=new IdentityHashMap<>();
    private static int count;
    static int generation;
    private GlassText() {}

    static Component label(String value,String font) {
        if (count>=LIMIT) { labels.clear(); count=0; }
        var byFont=labels.computeIfAbsent(font, k->new HashMap<>());
        var cached=byFont.get(value);
        if (cached!=null) return cached;
        var result=Component.literal(value);
        if (font!=null && !font.isEmpty()) {
            var face=new FontDescription.Resource(Identifier.parse(font));
            result.withStyle(style->style.withFont(face));
        }
        byFont.put(value,result);
        count++;
        return result;
    }

    static int width(Font font,Component label) {
        Integer width=widths.get(label);
        if (width!=null) return width;
        if (widths.size()>=LIMIT) widths.clear();
        int measured=font.width(label);
        widths.put(label,measured);
        return measured;
    }

    static void clear() {
        labels.clear();
        widths.clear();
        count=0;
        generation++;
    }
}

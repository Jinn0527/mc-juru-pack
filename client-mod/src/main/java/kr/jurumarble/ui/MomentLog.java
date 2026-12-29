package kr.jurumarble.ui;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Session-only public results. No chat, private votes or wishes are retained. */
final class MomentLog {
    enum Kind {
        ROLL("주사위", 1760, 0x9EE5FF), LAND("도착", 2800, 0xB5F0DB),
        VOTE("미니게임", 2460, 0xDDD1FF), CHAMPION("우승", 4820, 0xFFD899), FINISH("완주", 4020, 0xFFD899);
        final String label;
        final int ms, color;
        Kind(String label, int ms, int color) { this.label=label; this.ms=ms; this.color=color; }
        boolean medal() { return this==CHAMPION || this==FINISH; }
    }

    record Entry(Kind kind, UUID id, String actor, String title, String detail, long at) {
        int face() { return kind==Kind.ROLL ? title.charAt(0)-'0' : 0; }
        String headline() {
            return switch(kind) {
                case ROLL -> actor + "   ·   " + title;
                case LAND -> actor + "   ·   " + title;
                case VOTE, FINISH, CHAMPION -> title;
            };
        }
        String caption() {
            return switch (kind) {
                case ROLL -> actor;
                case LAND -> actor + "  ·  도착";
                case VOTE -> "다음 종목  ·  " + actor;
                case FINISH -> "주루마블  ·  우승";
                case CHAMPION -> detail + "  ·  우승";
            };
        }
    }

    private final ArrayList<Entry> entries = new ArrayList<>(12);
    Entry current;
    List<Entry> snapshot() { return List.copyOf(entries); }
    void clear() { entries.clear(); current=null; }
    private static String text(JsonObject o, String key) {
        if (!o.has(key) || !o.get(key).isJsonPrimitive() || !o.getAsJsonPrimitive(key).isString()) return "";
        String s=o.get(key).getAsString();
        if (s.length()>100) return "";
        return s.replaceAll("[§\\p{Cntrl}]","").strip();
    }
    Entry receive(JsonObject o, long now) {
        Kind kind;
        UUID id;
        try {
            kind=Kind.valueOf(text(o,"kind").toUpperCase(java.util.Locale.ROOT));
            id=o.has("id") ? UUID.fromString(text(o,"id")) : null;
        } catch (IllegalArgumentException bad) { return null; }
        String title=text(o,"title"), actor=text(o,"actor");
        if (title.isEmpty() || actor.isEmpty() || (kind==Kind.ROLL && !title.matches("[1-6]"))) return null;
        var e=new Entry(kind,id,actor,title,text(o,"detail"),now);
        if (entries.size()==12) entries.removeLast();
        entries.addFirst(e);
        if (current==null || !current.kind.medal() || kind.medal() || now-current.at>=current.kind.ms) current=e;
        return e;
    }
    static int opacity(long age, int duration, boolean still) {
        if (age<0 || age>=duration) return 0;
        if (still) return 255;
        return (int)(255*Math.min(1, Math.min(age/160.0,(duration-age)/250.0)));
    }
}

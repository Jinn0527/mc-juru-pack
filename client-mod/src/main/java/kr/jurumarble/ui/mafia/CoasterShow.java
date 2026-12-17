package kr.jurumarble.ui.mafia;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 새해 이벤트의 마법의 모래 열차 (그림은 Cine + shaders/core/coaster.fsh, 여기서는 글과 소리).
 * 서버: {"op":"coaster", "who":[탄 사람들], "plan":[첫 고리, 고리 간격, 도착 시작], "len":초, "lines":[{"t":언제,"d":얼마나,"s":글,"c":색}]} / {"op":"coaster","stop":true}
 * 탑승 명단 순서대로 한 칸에 두 명
 */
public final class CoasterShow {
	private CoasterShow() {}

	private record Line(float t, float d, String s, int c) {}
	private record Cue(float t, String id, float vol, float pitch) {}

	private static final FontDescription GALMURI=new FontDescription.Resource(Identifier.parse("jurumarble:galmuri"));
    private static boolean on;
    private static boolean awaitingLanding;
    private static long revealAt;
    private static long darkenAt,firstFrame;
    public static void entrance(boolean start){
        darkenAt=start?System.nanoTime():0;
        firstFrame=0;
    }
    private static float smooth(float x) {
        x=Math.clamp(x,0f,1f);
        return x*x*(3-2*x);
    }
	private static long at;
	private static float len;
	private static int cue;
	private static final List<Line> lines = new ArrayList<>();
	private static final List<Cue> cues = new ArrayList<>();

	static void init() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("jurumarble", "coaster_show"), (g, dt) -> draw(g));
	}

    public static void ride(boolean start,List<UUID> riders) {
        if(!start) {
            entrance(false);
            if(on && awaitingLanding){
                Cine.stop();
                awaitingLanding=false;
                long now=System.currentTimeMillis();
                // The stop packet precedes teleport and dock spawns. Cover those frames.
                if(now-at>=19000 && Minecraft.getInstance().level!=null) revealAt=now+180;
                else on=false;
            }
            return;
        }
        var player=Minecraft.getInstance().player;
        if(player==null)return;
        // Older servers omit the viewer.
        if(!riders.contains(player.getUUID())){
            riders=new ArrayList<>(riders);
            riders.add(0,player.getUUID());
        }
        riders=riders.subList(0,Math.min(9,riders.size()));
        float[] plan={2.1f,1.18f,17.05f,riders.size(),riders.indexOf(player.getUUID())};
        lines.clear();
        for(int i=0;i<13;i++)
            lines.add(new Line(gate(plan,i)-.22f,i==12?1.65f:1.15f,
                i==12?"12월 31일":(i+1)+"월",0xffe5a1));
        score(plan);
        at=System.currentTimeMillis();
        awaitingLanding=true; revealAt=0;
        len=20.85f; cue=0; on=true;
        Cine.coaster(len,riders,plan);
    }

	public static void set(JsonObject o) {
        awaitingLanding=false; revealAt=0;
		if (o.has("stop")) {
			if (on) Cine.stop();
			on = false;
			return;
		}
		List<UUID> who = new ArrayList<>();
		Minecraft me = Minecraft.getInstance();
		UUID self = me.player == null ? null : me.player.getUUID();
		if(self!=null) who.add(self);
		for (JsonElement e : o.getAsJsonArray("who")) { UUID u = UUID.fromString(e.getAsString()); if (!u.equals(self) && who.size() < 9) who.add(u); }
		JsonArray p = o.getAsJsonArray("plan");
		float[] plan = {p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat(), who.size()};
		len = o.get("len").getAsFloat();
		lines.clear();
		for (JsonElement e : o.getAsJsonArray("lines")) {
			JsonObject l = e.getAsJsonObject();
			lines.add(new Line(l.get("t").getAsFloat(), l.get("d").getAsFloat(), l.get("s").getAsString(), l.get("c").getAsInt()));
		}
		score(plan);
		Minecraft mc = Minecraft.getInstance();
		if (mc.gui.screen() != null && !(mc.gui.screen() instanceof PauseScreen)) mc.gui.setScreen(null);
		at = System.currentTimeMillis();
		cue = 0;
		on = true;
		Cine.coaster(len, who, plan);
	}

	/** 소리: 빨려 드는 바람 → 레일 덜컹이는 박자(점점 빨라짐) → 고리마다 휙 + 한 음씩 올라감 → 마지막 금빛 고리에 종 → 도착하면 화음 */
	private static float gate(float[] plan,int i) {
        float t=plan[0]+i*plan[1], v=9f+.36f*t;
        float offset=plan.length>4 ? 2.25f*((int)plan[4]/2) : 0;
        return t+2*offset/(v+(float)Math.sqrt(v*v+.72f*offset));
    }

    private static void score(float[] plan) {
		cues.clear();
		float arrive = plan[2];
		float[] scale = {0.5f, 0.561f, 0.63f, 0.667f, 0.749f, 0.841f, 0.944f, 1f, 1.122f, 1.26f, 1.335f, 1.498f, 1.682f};
		cues.add(new Cue(0.0f, "item.trident.riptide_3", 0.5f, 0.6f));
		cues.add(new Cue(0.3f, "entity.ender_dragon.flap", 0.6f, 0.6f));
		cues.add(new Cue(1.2f, "block.amethyst_block.resonate", 0.8f, 0.7f));
		for (float t = 1.8f, beat = 0.42f; t < arrive + 1.5f; t += beat, beat = Math.max(0.16f, beat * 0.985f))
			cues.add(new Cue(t, "block.chain.step", 0.35f, 0.8f + 0.2f * (t / arrive)));
		for (int i = 0; i < 13; i++) {
			float t = gate(plan,i);
			cues.add(new Cue(t - 0.15f, "item.trident.riptide_1", 0.25f, 1.4f));
			cues.add(new Cue(t, i < 12 ? "block.note_block.chime" : "block.bell.use", i < 12 ? 0.8f : 1f, i < 12 ? scale[i] : 1f));
		}
		cues.add(new Cue(gate(plan,12) + 0.1f, "block.beacon.power_select", 0.6f, 1.5f));
		cues.add(new Cue(arrive + 0.5f, "block.beacon.activate", 0.6f, 0.9f));
		cues.add(new Cue(arrive + 2.4f, "block.amethyst_block.chime", 1f, 0.75f));
		cues.add(new Cue(arrive + 2.6f, "block.amethyst_block.chime", 1f, 1f));
		cues.add(new Cue(arrive + 2.8f, "block.amethyst_block.chime", 1f, 1.26f));
		cues.sort((x, y) -> Float.compare(x.t, y.t));
	}

	private static int fade(int c, float a) { return (int) (255 * Math.max(0, Math.min(1, a))) << 24 | c & 0xFFFFFF; }

	private static void draw(GuiGraphicsExtractor g) {
        if(darkenAt!=0 && !on){
            float age=(System.nanoTime()-darkenAt)/1e9f;
            if(age<25)g.fill(0,0,g.guiWidth(),g.guiHeight(),fade(0,smooth(age/.62f)));
            else entrance(false);
            return;
        }
        if (!on) return;
		float t = (System.currentTimeMillis() - at) / 1000f;
		int w = g.guiWidth(), h = g.guiHeight();
		if(awaitingLanding && t>=len){
            if(t<len+4f){
                g.fill(0,0,w,h,0xFF000000);
                return;
            }
            // A lost server notification must never leave the screen black.
            ride(false,List.of());
        }
        if(revealAt!=0){
            float k=(System.currentTimeMillis()-revealAt)/1050f;
            if(k>=1){ on=false; revealAt=0; }
            else g.fill(0,0,w,h,fade(0,1-smooth(k)));
            return;
        }
        if (t > len) {      // 어두운 데서 게임 화면으로
			if(Cine.sanctuaryScene()) Cine.stop();
			float k = (t - len) / 0.9f;
			if (k >= 1) on = false; else g.fill(0, 0, w, h, fade(0, 1 - k));
			return;
		}
		while (cue < cues.size() && t >= cues.get(cue).t) {
			Cue c = cues.get(cue++);
			if (t - c.t < 0.5f) MafiaHud.sound(c.id, c.vol, c.pitch);
		}
        boolean ready=Cine.draw(g);
        if(darkenAt!=0){
            if(!ready){
                g.fill(0,0,w,h,0xFF000000);
                return;
            }
            if(firstFrame==0)firstFrame=System.nanoTime();
            float k=(System.nanoTime()-firstFrame)/900000000f;
            if(k<1)g.fill(0,0,w,h,fade(0,1-smooth(k)));
            else entrance(false);
        }else if(!ready && t>.3f)g.fill(0,0,w,h,0xFF120E0A);
		g.fill(0, 0, w, h, fade(0, awaitingLanding ? smooth((t-18.75f)/1.05f) : (t - len + .82f) / .49f));
		Minecraft mc = Minecraft.getInstance();
		for (Line l : lines) {
			float a = Math.min((t - l.t) / 0.4f, (l.t + l.d - t) / 0.4f);
			if (a <= 0.04f) continue;
			var label=Component.literal(l.s).withStyle(style->style.withFont(GALMURI));
			int tw = mc.font.width(label);
			float s = Math.min(h / 235f, w * 0.84f / (tw + 12));
			g.pose().pushMatrix();
			g.pose().translate(w / 2f, h * 0.1f);
			g.pose().scale(s, s);
			g.fill(-tw / 2 - 6, -5, tw / 2 + 6, 15, fade(0x04060F, a * 0.45f));
			g.text(mc.font, label, -tw / 2, 0, fade(l.c, a), true);
			g.pose().popMatrix();
		}
	}
}

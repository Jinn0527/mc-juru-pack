package kr.jurumarble.ui;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import kr.jurumarble.ui.mafia.Cine;
import kr.jurumarble.ui.mafia.MafiaHud;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.scores.Objective;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 술 점수판. 바닐라 사이드바(sul_view) 자리에 대신 그린다 (SidebarMixin).
 * 서버 메시지: {"op":"sul","game":,"mini":,"lap":,"laps":,"turn":이름,"next":이름,"phase":단계,
 *   "rows":[{"name","id","n","on","skip","why"}]} — 잔 많은 순. +1·순위 이동은 이전 메시지와 비교해 여기서 만든다.
 * 주황은 "차례"와 "방금 바뀐 잔"에만 쓴다. 색은 거들기만 한다: 내 줄 = 왼쪽 막대와 "나", 차례 = ▶ 와 위쪽 띠, 변화 = +1/-1 글자, 접속 끊김 = "나감".
 */
public final class SulHud {
	private static final int PANEL = 0xEB1E1512, HEAD = 0xFF33241C, MINE = 0xFF4A3426;
	private static final int AMBER = 0xFFFFB55C, INK = 0xFF2A170C, TEXT = 0xFFFFF6DF, SUB = 0xFFCDB9A3, DOWN = 0xFF8FD8FF;
	private static final int PAD = 5;
	private static final int WHITE=0xfffaf9ff, LIGHT=0xffd6d6ea, GOLD=0xffffd392;
	private static final long CHIP_MS = 6000, NEWS_MS = 10000;
	private static final java.util.regex.Pattern NAME = java.util.regex.Pattern.compile("\\w{3,}");
	private static final Gson JSON = new Gson();

	private record Row(String name, UUID id, int n, boolean on, int skip, String why) {}
	private record State(boolean game, boolean mini, int lap, int laps, String turn, String next, String phase, List<Row> rows) {}
	private record Change(int by, long at) {}

	private static State state;
	private static final Map<String, Change> changes = new HashMap<>();
	/** 다른 사람이 마셔서 밀리거나 오른 등수 (+ = 등수가 내려감) */
	private static final Map<String, Change> ranks = new HashMap<>();
	private static final Map<String, Float> ys = new HashMap<>();
	private static String news = "";
	private static long newsAt, turnAt, lastFrame;
	private static boolean checkFont=true;
	private static boolean pack;

	static void init() {
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(SulHud::clear));
	}

	private static void clear() { clearLayout(); state = null; changes.clear(); ranks.clear(); ys.clear(); news = ""; }

	static void clearLayout() {
		visible = null;
		checkFont = true;
		labels.clear();
	}

	private record Visible(State source, String me, List<Integer> rows, int[] positions, int[] places, String more) {}
	private static Visible visible;

	private static Visible select(State s, String me, int limit) {
		if (visible!=null && visible.source==s && visible.me.equals(me) && visible.rows.size()==limit) return visible;
		int n=s.rows.size(), mine=-1;
		for (int i=0;i<n;i++) if (s.rows.get(i).name.equals(me)) mine=i;
		var pick = new java.util.TreeSet<Integer>();
		for (int i : new int[]{0,mine,mine-1,mine+1}) if (i>=0 && i<n && pick.size()<limit) pick.add(i);
		for (int i=0;i<n && pick.size()<limit;i++) pick.add(i);
		List<Integer> show=List.copyOf(pick);
		var names=new java.util.HashSet<String>();
		int[] places=new int[limit];
		for (int k=0;k<limit;k++) {
			names.add(s.rows.get(show.get(k)).name);
			places[k]=rank(s.rows,show.get(k));
		}
		ys.keySet().retainAll(names);
		int gone=0;
		for (int i=0;i<n;i++) if (!s.rows.get(i).on && !pick.contains(i)) gone++;
		String more="외 " + (n-limit) + "명" + (gone>0 ? " · 나감 " + gone : "");
		return visible=new Visible(s,me,show,new int[limit],places,more);
	}

	static void set(JsonObject o) {
		State now = JSON.fromJson(o, State.class), old = state;
		if (now.rows == null || now.equals(old)) return;
		var player = Minecraft.getInstance().player;
		String me = player == null ? "" : player.getGameProfile().name();
		state = now;
		long t = System.currentTimeMillis();
		if (now.turn != null && (old == null || !now.turn.equals(old.turn)
				|| "TURN_WAIT".equals(now.phase) && !"TURN_WAIT".equals(old.phase))) turnAt = t;
		if (old == null) return;
		Map<String, Row> before = new HashMap<>();
		for (Row r : old.rows) before.put(r.name, r);
		List<Integer> moved = new ArrayList<>();
		for (int i = 0; i < now.rows.size(); i++) {
			Row r = now.rows.get(i), b = before.get(r.name);
			int by = b == null ? 0 : r.n - b.n;
			// 이유 없이 줄어든 건 새 판 시작이나 관리자 정정이라 알리지 않는다
			if (by < 0 && r.why == null) { changes.remove(r.name); ranks.remove(r.name); news = ""; continue; }
			if (by == 0) continue;
			changes.put(r.name, new Change(by, t));
			moved.add(i);
		}
		if (moved.isEmpty()) return;
		for (int i = 0; i < now.rows.size(); i++) {
			Row r = now.rows.get(i);
			for (int j = 0; j < old.rows.size(); j++) if (old.rows.get(j).name.equals(r.name) && r.n > 0 && old.rows.get(j).n > 0) {
				int by = rank(now.rows, i) - rank(old.rows, j);
				if (by != 0) ranks.put(r.name, new Change(by, t));
			}
		}
		newsAt = t;
		Row first = now.rows.get(moved.getFirst());
		if (moved.size() == 1) {
			int by = first.n - before.get(first.name).n;
			news = (first.name.equals(me) ? "나" : first.name) + " " + signed(by) + "잔" + (first.why == null ? "" : " · " + first.why);
		} else {
			// 흑기사처럼 넘긴 경우는 두 사람을 함께, 나머지는 인원만
			Row up = null, down = null;
			for (int i : moved) { Row r = now.rows.get(i); if (r.n > before.get(r.name).n) up = r; else down = r; }
			news = moved.size() == 2 && up != null && down != null && up.why != null ? (down.name.equals(me) ? "나" : down.name) + " → " + (up.name.equals(me) ? "나" : up.name) + " · " + up.why
					: (moved.stream().anyMatch(i -> now.rows.get(i).name.equals(me)) ? "나 포함 " : "") + moved.size() + "명이 마셨어요" + (first.why == null ? "" : " · " + first.why);
		}
	}

	private static String signed(int n) { return n > 0 ? "+" + n : "" + n; }

	private static int rank(List<Row> rows, int i) {
		int n = rows.get(i).n;
		while (i > 0 && rows.get(i - 1).n == n) i--;
		return i + 1;
	}

	private static boolean playing(Minecraft mc) {
		return mc.player != null && mc.gui.screen() == null && !mc.gui.hud.isHidden()
				&& !mc.player.isSpectator() && mc.getCameraEntity() == mc.player
				&& !Cine.filming() && !Cine.sanctuaryScene() && !SanctuarySky.scriptedCamera()
				&& !SanctuarySky.filming() && !MemoryScene.groupView() && !MafiaHud.on();
	}

	/** 시작 안내만 통합한다. 힘 게이지, 칸별 추가 주사위, 거절 사유는 그대로 표시한다. */
	public static boolean skipRollIntro(Component message) {
		if (!"내 차례 · 주사위를 들고 우클릭을 꾹 눌렀다 떼세요".equals(message.getString())) return false;
		Minecraft mc = Minecraft.getInstance();
		if (!GlassHud.turnHelp || !playing(mc)) return true;
		if (mc.level == null || state == null || !state.game || state.mini || state.phase == null
				|| !mc.player.getGameProfile().name().equals(state.turn)) return false;
		Objective view = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
		return view != null && "sul_view".equals(view.getName());
	}

	private static String guidance(Minecraft mc, TurnGuide.Hint hint, boolean compact) {
		if (hint != TurnGuide.Hint.ROLL) return hint.label;
		var use = mc.options.keyUse;
		if (use.isUnbound()) return "아이템 사용 키 설정 필요";
		if (compact) return use.isDefault() ? "우클릭 꾹 눌러 떼기" : "사용 키 꾹 눌러 떼기";
		return use.isDefault() ? hint.label : "주사위 들고 사용 키 꾹 눌러 떼기";
	}

	/** 바닐라 사이드바 대신 그렸으면 true */
	public static boolean draw(GuiGraphicsExtractor g, Objective shown) {
		State s = state;
		Minecraft mc = Minecraft.getInstance();
		if (s == null || mc.player == null || !shown.getName().equals("sul_view")) return false;
		if (GlassHud.hideOverlays()) return true;
		boolean liquid=GlassHud.liquid();
		int W=liquid?182:160, ROW=liquid?21:14;
		long t = System.currentTimeMillis();
		float dt = Math.min(.1f, (t - lastFrame) / 1000f);
		lastFrame = t;
		if (checkFont) {
			checkFont=false;
			pack = mc.getResourceManager().getResource(Identifier.parse("jurumarble:font/galmuri.json")).isPresent();
		}
		String me = mc.player.getGameProfile().name();

		// GUI 배율이 3 이상이면 한 단계 작게 (픽셀이 정수로 맞아야 글자가 안 뭉갠다)
		int gui = (int) Math.round(mc.getWindow().getGuiScale());
		float scale = gui >= 3 ? (gui - 1f) / gui : 1f;
		boolean glass = GlassHud.active();
		if (glass && GlassHud.large && g.guiWidth() >= 540) scale = 1f;
		float sw = g.guiWidth() / scale, sh = g.guiHeight() / scale;
		boolean turn = s.game && !s.mini && s.turn != null, fresh = !news.isEmpty() && t - newsAt < NEWS_MS;

		TurnGuide.Hint hint = TurnGuide.hint(turn && GlassHud.turnHelp && playing(mc), s.phase, me, s.turn, s.next);
		// 처음에만 조작법을 보여 주고 다음 참가자 이름으로 돌아간다.
		if (hint == TurnGuide.Hint.ROLL && t - turnAt >= 6000) hint = TurnGuide.Hint.NONE;
		boolean guided = hint != TurnGuide.Hint.NONE;
		int glow = hint == TurnGuide.Hint.ROLL ? TurnGuide.glint(t - turnAt, (GlassHud.still || GlassHud.reduceMotion)) : 0;
		boolean tiny = sw < W * 3f || sh < 15 + 32 + s.rows.size() * ROW + 15 + 90;   // 창이 작음
		boolean separate = glass && sw >= 445;
		int top = (liquid ? 25 : glass ? 20 : 15) + (turn && !separate ? tiny ? 18 : 32 : 0), foot = fresh ? 15 : 0;
		int fit = Math.max(4, (int) ((sh - top - 15 - 90) / ROW));
		int limit = Math.min(s.rows.size(), tiny || s.mini && !fresh ? 4 : fit);
		Visible layout = select(s, me, limit);
		List<Integer> show = layout.rows;
		int hidden = s.rows.size() - show.size();
		int h = top + 3 + show.size() * ROW + (hidden > 0 ? 15 : 2) + foot + (liquid ? 5 : 0);

		g.pose().pushMatrix();
		g.pose().scale(scale, scale);
		// 윗선은 늘 같은 자리: "방금" 줄이나 미니게임 접힘으로 높이가 바뀌어도 판이 위아래로 튀지 않게
		int full = 15 + (s.game ? tiny ? 18 : 32 : 0) + 5 + Math.min(s.rows.size(), tiny ? 4 : fit) * ROW;
		if (glass) {
			if (separate && turn) {
				boolean my = s.turn.equals(me);
				String who = my ? "내 차례" : clip(mc,s.turn,65)+" 차례";
				String next = s.next == null ? "" : "다음  "+clip(mc,s.next.equals(me)?"나":s.next,54);
				if (guided) {
					String message = guidance(mc, hint, false);
					int room = Math.round(sw) - W - 28 - width(mc,who) - 30;
					if (hint != TurnGuide.Hint.NEXT && !next.isEmpty()
							&& width(mc,message) + width(mc,"    ") + width(mc,next) <= room) message += "    " + next;
					next = clip(mc,message,room);
				}
				int tw = width(mc,who)+width(mc,next)+30;
				int tx = Math.round((sw-tw)/2);
				tx = GlassHud.mirror ? Math.max(tx,W+20) : Math.min(tx,Math.round(sw)-W-20-tw);
				GlassHud.card(g,tx,8,tw,22);
				GlassHud.panel(g,tx+2,10,width(mc,who)+12,18,my?2:1,255);
				if (glow > 0) GlassHud.surface(g,tx+2,10,width(mc,who)+12,18,(glow << 24) | 0xffffff);
				text(g,mc,who,tx+8,15,my?INK:TEXT);
				text(g,mc,next,tx+tw-width(mc,next)-8,15,hint == TurnGuide.Hint.NEXT ? 0xff98f5e1 : TEXT);
			}
			g.pose().translate(GlassHud.mirror ? 8 : Math.round(sw-W-8),8);
			if (liquid) {
				ChatGlass.Pane.RANK.draw(g,0,0,W,h,255);
				g.fill(10,23,W-10,24,0x35ffffff);
				text(g,mc,"술 순위",12,8,WHITE);
			} else {
				GlassHud.card(g,0,0,W,h);
				g.fill(6,17,W-6,18,0x32ffffff);
				text(g,mc,"술 순위",PAD+3,5,0xffffdfab);
			}
		} else {
			g.pose().translate(Math.round(sw - W - 4), Math.max(4, Math.round((sh - full) / 2 - 16)));
			g.fill(1, 0, W - 1, h, PANEL);
			g.fill(0, 1, 1, h - 1, PANEL);
			g.fill(W - 1, 1, W, h - 1, PANEL);
			g.fill(1, 0, W - 1, 15, HEAD);
			g.fill(1, 0, W - 1, 1, AMBER);
			text(g, mc, "주루마블 시즌2", PAD, 4, TEXT);
		}
		String right = glass && !s.game && !s.mini ? "시즌 2" : s.mini && !fresh ? "미니게임 중" : s.game ? s.lap + "/" + s.laps + "바퀴" : "술 순위";
		if (liquid) {
			int rw=width(mc,right);
			ChatGlass.lens(g,W-rw-22,5,rw+14,14,ChatGlass.Tint.MIST);
			text(g,mc,right,W-rw-15,8,GOLD);
		} else text(g, mc, right, W - PAD - width(mc, right) - (glass ? 3 : 0), glass ? 5 : 4, SUB);

		if (turn && !separate) {
			if (liquid) {
				g.pose().pushMatrix();
				g.pose().translate(0,8);
			}
			boolean my = s.turn.equals(me);
			g.fill(3, 17, W - 3, tiny ? 32 : 46, my ? AMBER : HEAD);
			if (glow > 0) g.fill(3, 17, W - 3, tiny ? 32 : 46, (glow << 24) | 0xffffff);
			arrow(g, PAD + 3, 21, my ? INK : AMBER);
			String who = my ? "내 차례예요!" : clip(mc, s.turn, W - 60) + " 차례";
			String next = s.next == null ? "다음 사람 없음" : "다음  " + (s.next.equals(me) ? "나" : s.next);
			if (guided) {
				next = guidance(mc,hint,true);
				if (tiny) {
					who = my ? "내 차례" : clip(mc, s.turn, W - width(mc,next) - 34);
					next = clip(mc,next,W - width(mc,who) - 33);
				}
			}
			text(g, mc, who, PAD + 13, 21, my ? INK : TEXT);
			int note = my ? INK : guided ? 0xff98f5e1 : SUB;
			if (!tiny) text(g, mc, clip(mc, next, W - 24), PAD + 13, 34, note);
			else if (width(mc, who) + width(mc, next) < W - 32) text(g, mc, next, W - PAD - 2 - width(mc, next), 21, note);
			if (liquid) g.pose().popMatrix();
		}

		int y0 = top + 2;
		int[] rowY = layout.positions;
		for (int k = 0; k < show.size(); k++) {
			int i = show.get(k);
			Row r = s.rows.get(i);
			float want = y0 + k * ROW, y = ys.getOrDefault(r.name, want);
			y = (glass && (GlassHud.still || GlassHud.reduceMotion)) || Math.abs(want - y) < .5f ? want : y + (want - y) * (1 - (float) Math.exp(-9 * dt));   // 순위가 바뀌면 미끄러져 이동
			ys.put(r.name, y);
			rowY[k] = Math.round(y);
			boolean my = r.name.equals(me);
			if (my && liquid) ChatGlass.lens(g,5,rowY[k],W-10,ROW,ChatGlass.Tint.TURN);
			else if (my && glass) GlassHud.panel(g,3,rowY[k],W-6,ROW,1,230);
			else if (my) g.fill(3, rowY[k], W - 3, rowY[k] + ROW, MINE);
			if (my && !glass) g.fill(1, rowY[k], 3, rowY[k] + ROW, TEXT);
		}
		for (int k = 0; k < rowY.length; k++) {   // 옆 줄 배경이 글자를 덮지 않게 배경을 다 깐 뒤에
			Row r = s.rows.get(show.get(k));
			row(g, mc, W, ROW, r, layout.places[k], rowY[k], r.name.equals(me), turn && r.name.equals(s.turn), t);
		}
		if (hidden > 0) {
			String more = layout.more;
			text(g, mc, more, (W - width(mc, more)) / 2, y0 + show.size() * ROW + 2, SUB);
		}
		if (fresh) {
			g.fill(PAD, h - 15, W - PAD, h - 14, 0x60FFB55C);
			text(g, mc, clip(mc, news, W - 2 * PAD - 28), PAD + 28, h - 11, TEXT);
			text(g, mc, "방금", PAD, h - 11, AMBER);
		}
		g.pose().popMatrix();
		return true;
	}

	private static void row(GuiGraphicsExtractor g, Minecraft mc, int W, int ROW, Row r, int rank, int y, boolean mine, boolean turn, long t) {
		boolean liquid=GlassHud.liquid();
		int baseline=y+(liquid?6:3);
		boolean first = rank == 1 && r.n > 0;
		String no = r.n == 0 ? "-" : "" + rank;   // 안 마셨으면 등수 없음
		text(g, mc, no, (liquid?20:14) - width(mc, no), baseline, liquid?(first?GOLD:LIGHT):first ? TEXT : SUB);
		PlayerInfo info = r.id == null || mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(r.id);
		UUID id = r.id != null ? r.id : UUIDUtil.createOfflinePlayerUUID(r.name);
		var skin=info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
		if (liquid) ChatGlass.head(g,skin.body().texturePath(),26,y+4,13,r.on?255:145);
		else {
			PlayerFaceExtractor.extractRenderState(g,skin,18,y+2,9);
			if (!r.on) g.fill(18,y+2,27,y+11,0x801E1512);
		}

		int x = W - (liquid?12:PAD);
		String cups = r.n + "잔";
		x -= width(mc, cups);
		text(g, mc, cups, x, baseline, liquid?(first?GOLD:WHITE):r.on ? TEXT : SUB);
		Change c = changes.get(r.name), rk = ranks.get(r.name);
		String tag = null;
		int bg = 0, fg = SUB;
		if (c != null && t - c.at < CHIP_MS) { tag = signed(c.by); bg = c.by > 0 ? AMBER : DOWN; fg = INK; }
		else if (!r.on) tag = "나감";
		else if (rk != null && t - rk.at < CHIP_MS) tag = (rk.by > 0 ? "↓" : "↑") + Math.abs(rk.by);
		else if (r.skip > 0) tag = "쉼" + r.skip;
		else if (turn && !liquid) arrow(g, W - PAD - Math.max(23, width(mc, cups) + 3) - 8, baseline + 1, AMBER);
		x = W - (liquid?12:PAD) - Math.max(23, width(mc, cups) + 3);
		if (liquid && turn && tag==null) {
			x-=8;
			arrow(g,x,baseline+1,GOLD);
			x-=3;
		}
		if (tag != null) {
			x -= width(mc, tag) + 2;
			if (bg != 0) g.fill(x - 2, y + 1, x + width(mc, tag) + 1, y + ROW - 1, bg);
			text(g, mc, tag, x, baseline, fg);
			x -= 4;
		}
		int nx = liquid?45:30;
		if (mine) {
			text(g, mc, "나", nx, baseline, liquid?GOLD:TEXT);
			nx += width(mc, "나") + 5;
		}
		int nameColor=liquid ? (mine?WHITE:0xff000000|ChatRows.pastel(r.name)) : TEXT;
		text(g,mc,clip(mc,r.name,x-nx),nx,baseline,r.on?nameColor:SUB);
	}

	/**
	 * 글꼴은 서버 리소스팩에 있다. 팩을 안 받았으면 네모로 나오므로 기본 글꼴로 그린다.
	 * 닉네임은 늘 기본 글꼴: 갈무리는 숫자 0 과 글자 O 가 똑같이 생겼다. 갈무리는 12px 상자라 줄 높이를 맞춰 준다.
	 */
	private record Run(Component text,int x,int dy) {}
	private record Label(Run[] runs,int width) {}
	private static final Map<String,Label> labels=new HashMap<>();

	private static Label measure(Minecraft mc,String value) {
		var parts=new ArrayList<Run>();
		var m=NAME.matcher(value);
		int x=0;
		for (int at=0;at<value.length();) {
			boolean match=pack && m.find(at);
			boolean name=match && m.start()==at;
			int end=name ? m.end() : match ? m.start() : value.length();
			var c=GlassText.label(value.substring(at,end),pack && !name ? "jurumarble:galmuri" : null);
			parts.add(new Run(c,x,!pack ? 0 : name ? 2 : -2));
			x+=GlassText.width(mc.font,c);
			at=end;
		}
		return new Label(parts.toArray(Run[]::new),x);
	}

	private static int run(GuiGraphicsExtractor g, Minecraft mc, String s, int x, int y, int color) {
		Label label=labels.get(s);
		if (label==null) {
			if (labels.size()>=512) labels.clear();
			label=measure(mc,s);
			labels.put(s,label);
		}
		if (g!=null) for (Run part:label.runs) g.text(mc.font,part.text,x+part.x,y+part.dy,color,false);
		return label.width;
	}

	private static int width(Minecraft mc, String s) { return run(null, mc, s, 0, 0, 0); }

	private static String clip(Minecraft mc, String s, int w) {
		if (width(mc, s) <= w) return s;
		while (!s.isEmpty() && width(mc, s + "…") > w) s = s.substring(0, s.length() - 1);
		return s + "…";
	}

	/** 오른쪽을 가리키는 7px 세모 (갈무리 글꼴에 ▶ 가 없음) */
	private static void arrow(GuiGraphicsExtractor g, int x, int y, int color) {
		for (int i = 0; i < 4; i++) g.fill(x + i, y + i, x + i + 1, y + 7 - i, color);
	}

	/** y = 글자 윗선 */
	private static void text(GuiGraphicsExtractor g, Minecraft mc, String s, int x, int y, int color) { run(g, mc, s, x, y, color); }

	private SulHud() { }
}

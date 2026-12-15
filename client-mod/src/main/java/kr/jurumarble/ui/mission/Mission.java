package kr.jurumarble.ui.mission;

import java.util.Random;

/** 미션 하나 (마크 코드에 기대지 않음). 판 320×218, 놀이 칸은 y 28~190. 종류 이름은 플러그인 Missions.Kind 와 맞춤 */
public abstract class Mission {
	public static final String[] KINDS = {"wires", "card", "pour", "leaves", "radio", "bells", "mosquito", "bolts"};

	protected static final float PI = (float) Math.PI;
	protected static final int RED = 0xFFE5484D, BLUE = 0xFF3E8BFF, YEL = 0xFFFFC53D, GRN = 0xFF46C36F, DARK = 0xFF232833;

	public final String title, hint;
	protected final Random rnd;
	protected float mx, my, time;
	protected boolean held, done;
	/** 소리 내는 곳 (MissionScreen 이 끼움) */
	public Pen snd;

	protected Mission(String title, String hint, long seed) {
		this.title = title;
		this.hint = hint;
		rnd = new Random(seed);
	}

	public static Mission of(String kind, long seed) {
		return switch (kind) {
			case "wires" -> new MissionsA.Wires(seed);
			case "card" -> new MissionsA.Card(seed);
			case "pour" -> new MissionsA.Pour(seed);
			case "leaves" -> new MissionsA.Leaves(seed);
			case "radio" -> new MissionsB.Radio(seed);
			case "bells" -> new MissionsB.Bells(seed);
			case "mosquito" -> new MissionsB.Mosquito(seed);
			case "bolts" -> new MissionsB.Bolts(seed);
			default -> null;
		};
	}

	public abstract void draw(Pen g);
	protected void update(float dt) {}
	protected void down() {}
	protected void up() {}
	protected void drag() {}

	public final boolean isDone() { return done; }

	public final void tick(float dt) {
		if (done) return;
		time += dt;
		update(dt);
	}

	public final void mouse(float x, float y) {
		mx = x;
		my = y;
		if (held && !done) drag();
	}

	public final void press(float x, float y) {
		mx = x;
		my = y;
		held = true;
		if (!done) down();
	}

	public final void release(float x, float y) {
		mx = x;
		my = y;
		held = false;
		if (!done) up();
	}

	protected void s(String id, float vol, float pitch) { if (snd != null) snd.sound(id, vol, pitch); }
	protected void click() { s("ui.button.click", 0.4f, 1.4f); }
	protected void good(float p) { s("block.note_block.chime", 0.8f, p); }
	protected void bad() { s("block.note_block.bass", 0.9f, 0.6f); }
	protected static float dist(float a, float b, float c, float d) { return (float) Math.hypot(a - c, b - d); }
	protected static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }
	protected static float cos(float a) { return (float) Math.cos(a); }
	protected static float sin(float a) { return (float) Math.sin(a); }
	/** 각도 차이를 -π~π 로 */
	protected static float wrap(float d) { return d > PI ? d - 2 * PI : d < -PI ? d + 2 * PI : d; }
}

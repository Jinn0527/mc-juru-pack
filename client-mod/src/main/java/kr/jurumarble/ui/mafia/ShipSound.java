package kr.jurumarble.ui.mafia;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * 우주선 소리: 평소에는 기계가 낮게 웅 하다가, 정전이면 힘이 빠지듯 끊기고 가끔 쇠가 삐걱거림.
 * 원자로가 터지려 하면 바닥이 울리고 화면이 조금씩 떨림 (남은 시간이 적을수록 세게).
 * 삐걱 소리는 각자 아무 때나, 방향 없이 남 → 누가 어디 있는지 알려 주지 않음.
 */
public final class ShipSound {
	private ShipSound() {}

	private static final RandomSource R = RandomSource.create();
	private static Loop hum, rumble;
	private static float power, shake;   // 기계가 도는 힘 · 떨림 세기 (0~1)
	private static long groanAt;

	/** 한 틱마다 (게임 밖에서도 불러야 꺼짐) */
	static void tick(Minecraft mc, boolean ship, String now) {
		if (mc.level == null || mc.isPaused()) return;
		boolean dark = now.equals("lights"), melt = now.equals("reactor");
		power = ship && !dark ? Math.min(1, power + 0.03f) : Math.max(0, power - (dark ? 0.045f : 0.1f));
		float bad = 1 - Math.max(0, Math.min(1, MafiaHud.leftMs() / 45000f));
		float want = ship && melt ? 0.25f + 0.75f * bad : 0;
		shake += (want - shake) * (want > shake ? 0.06f : 0.12f);
		if (want == 0 && shake < 0.005f) shake = 0;

		hum = loop(mc, hum, "ship.hum", power > 0);
		if (hum != null) hum.set(0.22f * power, 0.5f + 0.18f * power);
		rumble = loop(mc, rumble, "ship.rumble", shake > 0);
		if (rumble != null) rumble.set(0.75f * shake, 0.5f + 0.22f * shake);

		long t = System.currentTimeMillis();
		if (!ship || !dark) groanAt = 0;
		else if (groanAt == 0) groanAt = t + 5000 + R.nextInt(5000);   // 먼저 조용해지고
		else if (t >= groanAt) {
			groanAt = t + 13000 + R.nextInt(15000);
			mc.getSoundManager().play(new SimpleSoundInstance(id("ship.groan"), SoundSource.AMBIENT, 0.22f + R.nextFloat() * 0.13f, 0.6f + R.nextFloat() * 0.25f, R, false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
		}
	}

	/** 화면을 돌릴 각도 (도). axis 0 = 좌우, 1 = 위아래. 설정의 "왜곡 효과"를 줄이면 같이 줄어듦 */
	public static float shake(int axis) {
		if (shake <= 0) return 0;
		double t = System.nanoTime() / 1e9, a = axis * 37.7;
		double n = Math.sin(t * 47 + a) * 0.5 + Math.sin(t * 31.3 + a * 2) * 0.3 + Math.sin(t * 73.1 + a * 3) * 0.2;
		double swell = 0.65 + 0.35 * Math.sin(t * 1.9) * Math.sin(t * 0.83);   // 세졌다 약해졌다
		return (float) (n * swell * Math.pow(shake, 1.4) * (axis == 0 ? 0.4 : 0.6) * Minecraft.getInstance().options.screenEffectScale().get());
	}

	private static Identifier id(String s) { return Identifier.fromNamespaceAndPath("jurumarble_ui", s); }

	private static Loop loop(Minecraft mc, Loop l, String name, boolean want) {
		if (!want) { if (l != null) l.end(); return null; }
		if (l != null && (mc.getSoundManager().isActive(l) || mc.player != null && mc.player.tickCount % 20 != 0)) return l;
		l = new Loop(SoundEvent.createVariableRangeEvent(id(name)));
		mc.getSoundManager().play(l);
		return l;
	}

	private static final class Loop extends AbstractTickableSoundInstance {
		Loop(SoundEvent e) {
			super(e, SoundSource.AMBIENT, R);
			looping = true;
			relative = true;
			attenuation = Attenuation.NONE;
			volume = 0.001f;
			pitch = 0.5f;
		}
		void set(float v, float p) { volume = v; pitch = p; }
		void end() { stop(); }
		@Override public boolean canStartSilent() { return true; }
		@Override public void tick() {}
	}
}

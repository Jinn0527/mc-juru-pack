package kr.jurumarble.ui.mafia;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * 우주선 소리: 평소에는 기계가 낮게 웅 하다가, 정전이면 힘이 빠지듯 끊기고 가끔 쇠가 삐걱거림.
 * 원자로가 터지려 하면 바닥이 울리고 화면이 조금씩 떨림 (남은 시간이 적을수록 세게).
 *   방사능 측정기가 치지직 튀는데, 시간이 적을수록 · 고치는 자리에 가까울수록 잦아짐.
 * 통신이 마비되면 무전 잡음이 깔리고 (통신실에 가까울수록 큼) 가끔 알아들을 수 없는 목소리가 섞임.
 * 산소가 새면 경적이 울리고 안내 방송이 되풀이됨.
 * 삐걱 소리는 각자 아무 때나, 방향 없이 남 → 누가 어디 있는지 알려 주지 않음.
 */
public final class ShipSound {
	private ShipSound() {}

	private static final RandomSource R = RandomSource.create();
	private static Loop hum, rumble;
	private static Live geiger, radio, alarm, night;
	private static float power, tick, hiss, shake, siren;   // 기계가 도는 힘 · 떨림 세기 (0~1)
	private static long groanAt;

	/** 한 틱마다 (게임 밖에서도 불러야 꺼짐) */
	static void tick(Minecraft mc, boolean ship, String now) {
		if (mc.level == null || mc.player == null || mc.isPaused()) return;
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

		double d = kr.jurumarble.ui.TaskHud.toFix(mc.player);
		float near = d < 0 ? 0.2f : (float) Math.max(0, Math.min(1, 1 - d / 50));
		tick = fade(tick, ship && melt, 0.1f);
		geiger = live(mc, geiger, Synth.Geiger::new, tick > 0);
		if (geiger != null) {
			((Synth.Geiger) geiger.synth).perSec = 3 + 62 * (float) Math.pow(bad, 1.4) * (0.6f + 0.6f * near) + 14 * near;
			geiger.set((0.34f + 0.3f * near) * tick, 1);
		}
		hiss = fade(hiss, ship && now.equals("comms"), 0.12f);
		radio = live(mc, radio, Synth.Radio::new, hiss > 0);
		if (radio != null) radio.set((0.28f + 0.5f * near * near) * hiss, 1);

		siren = fade(siren, ship && now.equals("oxygen"), 0.15f);
		alarm = live(mc, alarm, Synth.Alarm::new, siren > 0);
		if (alarm != null) alarm.set(0.6f * siren, 1);

		long t = System.currentTimeMillis();
		if (!ship || !dark) groanAt = 0;
		else if (groanAt == 0) groanAt = t + 5000 + R.nextInt(5000);   // 먼저 조용해지고
		else if (t >= groanAt) {
			groanAt = t + 13000 + R.nextInt(15000);
			mc.getSoundManager().play(new SimpleSoundInstance(id("ship.groan"), SoundSource.AMBIENT, 0.22f + R.nextFloat() * 0.13f, 0.6f + R.nextFloat() * 0.25f, R, false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
		}
	}

	/** 별 보기 장면의 밤 소리. vol 0 이면 끔 (화면을 그릴 때마다 불러도 됨) */
	static void night(float vol) { night(vol, 0); }

	static void night(float vol, float lake) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) { night = null; return; }
		night = live(mc, night, Synth.Night::new, vol > 0.001f);
		if (night != null) {
			((Synth.Night) night.synth).lake = lake;
			night.set(vol, 1);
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

	private static float fade(float v, boolean on, float by) { return on ? Math.min(1, v + by) : Math.max(0, v - by); }

	private static Live live(Minecraft mc, Live l, Supplier<Synth> make, boolean want) {
		if (!want) { if (l != null) l.end(); return null; }
		if (l != null && (mc.getSoundManager().isActive(l) || mc.player.tickCount % 20 != 0)) return l;
		l = new Live(make.get());
		mc.getSoundManager().play(l);
		return l;
	}

	/** 파일 대신 Synth 가 만드는 소리를 조금씩 이어서 틂 */
	private static final class Live extends Loop {
		final Synth synth;
		Live(Synth s) {
			super(SoundEvent.createVariableRangeEvent(id("ship.live")));
			synth = s;
			pitch = 1;
		}

		@Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary lib, Identifier id, boolean repeat) {
			return CompletableFuture.completedFuture(new AudioStream() {
				private static final int N = Synth.RATE * 3 / 20;   // 0.15초씩 (네 개를 미리 만들어 둠)
				private final float[] f = new float[N];
				@Override public AudioFormat getFormat() { return new AudioFormat(Synth.RATE, 16, 1, true, false); }
				@Override public ByteBuffer read(int size) {
					synth.fill(f, N);
					ByteBuffer b = ByteBuffer.allocateDirect(N * 2).order(ByteOrder.LITTLE_ENDIAN);
					for (float v : f) b.putShort((short) (Math.max(-1, Math.min(1, v)) * 32000));
					return b.flip();
				}
				@Override public void close() {}
			});
		}
	}

	private static final java.util.Map<String, short[]> CLIPS = new java.util.HashMap<>();

	/** voice/이름.pcm 을 한 번 틂 */
	static void clip(String name) {
		short[] s = CLIPS.computeIfAbsent(name, Synth::pcm);
		if (s.length > 0) Minecraft.getInstance().getSoundManager().play(new Clip(s));
	}

	private static final class Clip extends Loop {
		private final short[] data;
		Clip(short[] s) {
			super(SoundEvent.createVariableRangeEvent(id("ship.live")));
			data = s;
			looping = false;
			volume = 0.75f;
			pitch = 0.95f + R.nextFloat() * 0.1f;
		}

		@Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary lib, Identifier id, boolean repeat) {
			return CompletableFuture.completedFuture(new AudioStream() {
				private int at;
				@Override public AudioFormat getFormat() { return new AudioFormat(Synth.RATE, 16, 1, true, false); }
				@Override public ByteBuffer read(int size) {
					int n = Math.min(Synth.RATE / 4, data.length - at);
					if (n <= 0) return null;   // 끝
					ByteBuffer b = ByteBuffer.allocateDirect(n * 2).order(ByteOrder.LITTLE_ENDIAN);
					for (int i = 0; i < n; i++) b.putShort(data[at++]);
					return b.flip();
				}
				@Override public void close() {}
			});
		}
	}

	private static Loop loop(Minecraft mc, Loop l, String name, boolean want) {
		if (!want) { if (l != null) l.end(); return null; }
		if (l != null && (mc.getSoundManager().isActive(l) || mc.player != null && mc.player.tickCount % 20 != 0)) return l;
		l = new Loop(SoundEvent.createVariableRangeEvent(id(name)));
		mc.getSoundManager().play(l);
		return l;
	}

	private static class Loop extends AbstractTickableSoundInstance {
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

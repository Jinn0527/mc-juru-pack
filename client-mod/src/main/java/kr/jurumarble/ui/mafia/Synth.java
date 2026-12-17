package kr.jurumarble.ui.mafia;

import java.util.Random;

/**
 * 그 자리에서 계산해 만드는 소리 (마크 코드에 기대지 않음, 트는 것은 ShipSound).
 * Geiger = 방사능 측정기의 치지직, Radio = 무전 잡음 + 가끔 알아들을 수 없는 목소리.
 * fill 은 소리 스레드가, 공개 값은 게임 스레드가 씀.
 */
abstract class Synth {
	static final int RATE = 22050;
	protected final Random r = new Random();

	/** 모드 안의 voice/이름.pcm (16비트, 22050) */
	static short[] pcm(String name) {
		try (var in = Synth.class.getResourceAsStream("/assets/jurumarble_ui/voice/" + name + ".pcm")) {
			var b = java.nio.ByteBuffer.wrap(in.readAllBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer();
			short[] s = new short[b.remaining()];
			b.get(s);
			return s;
		} catch (Exception e) { return new short[0]; }
	}

	/** 다음 n 칸을 채움 (-1~1) */
	abstract void fill(float[] out, int n);

	/** 천천히 흔들리는 0~1 */
	protected final class Drift {
		private final float hz;
		private float from = r.nextFloat(), to = r.nextFloat(), t;
		Drift(float hz) { this.hz = hz; }
		float next() {
			t += hz / RATE;
			if (t >= 1) { t -= 1; from = to; to = r.nextFloat(); }
			float s = t * t * (3 - 2 * t);
			return from + (to - from) * s;
		}
	}

	/** 한 음높이만 울리게 (공명) */
	protected static final class Ring {
		private float a, b;
		float next(float in, float hz, float width) {
			double q = Math.exp(-Math.PI * width / RATE), c = 2 * q * Math.cos(2 * Math.PI * hz / RATE);
			float y = (float) ((1 - q) * in + c * a - q * q * b);
			b = a;
			return a = y;
		}
	}

	static final class Geiger extends Synth {
		/** 1초에 몇 번 튀는지 */
		volatile float perSec = 4;
		private final Drift swell = new Drift(2.6f), tone = new Drift(0.7f);
		private float amp, phase, step;
		private int age;

		@Override void fill(float[] out, int n) {
			for (int i = 0; i < n; i++) {
				float s = swell.next(), hi = tone.next();
				if (r.nextFloat() < perSec * (0.25f + 2.2f * s * s) / RATE) {   // 고르지 않게 몰려서 튐
					amp = 0.45f + 0.55f * r.nextFloat();
					step = (float) (2 * Math.PI * (2100 + 900 * hi + 700 * r.nextFloat()) / RATE);
					phase = 0;
					age = 0;
				}
				float e = amp * (float) Math.exp(-age / (RATE * 0.0011));
				out[i] = age < 3 ? amp * (1 - 2 * (age & 1)) * 0.8f : e * ((float) Math.sin(phase) * 0.75f + (r.nextFloat() * 2 - 1) * 0.35f);
				phase += step;
				age++;
			}
		}
	}

	/** 산소 경보: 경적이 울리고, 안내 방송이 나올 때는 작아짐 */
	static final class Alarm extends Synth {
		private static final int EVERY = RATE * 13 / 2;   // 방송은 6.5초마다
		private static short[] voice;
		private int at = EVERY - RATE * 2;                // 경적이 두 번쯤 울린 뒤 첫 방송
		private float phase, low, duck = 1;

		private static short[] voice() { return voice != null ? voice : (voice = pcm("oxygen")); }   // 목소리가 없으면 경적만

		private int t;
		@Override void fill(float[] out, int n) {
			short[] v = voice();
			for (int i = 0; i < n; i++) {
				if (++at >= EVERY) at = 0;
				boolean talk = at < v.length - RATE / 2;
				duck += ((talk ? 0.16f : 1) - duck) * 0.0006f;
				float s = (float) (t++ % (RATE * 19 / 10)) / RATE, env = Math.min(1, s * 40) * Math.max(0, Math.min(1, (1.05f - s) * 14));
				phase += (s < 0.5f ? 415 : 554) / (float) RATE;
				if (phase >= 1) phase -= 1;
				float p2 = phase * 2 % 1, raw = (phase * 2 - 1) * 0.7f + (p2 * 2 - 1) * 0.3f;
				low += (raw - low) * 0.38f;
				out[i] = (float) Math.tanh(low * 1.6f) * env * 0.34f * duck + (at < v.length ? v[at] / 32768f : 0);
			}
		}
	}

	static final class Radio extends Synth {
		/** 모음마다 입안이 울리는 높이 */
		private static final int[][] VOWEL = {{760, 1250, 2550}, {310, 2250, 2950}, {340, 820, 2350}, {500, 1800, 2500}, {520, 920, 2450}, {390, 1450, 2350}};
		/** 켜질 때 잡음이 확 커졌다 잦아듦 */
		private float start = 1;
		private int wait = (int) (RATE * 3.5), talk, syl, sylLen, cut, squelch;
		private float lo, lo2, hp, hpIn, f0 = 120, glottal, whistle, hiss, low1, low2;
		private boolean mute;
		private int[] v = VOWEL[0], next = VOWEL[1];
		private final Ring[] mouth = {new Ring(), new Ring(), new Ring()};
		private final Drift level = new Drift(1.7f), chop = new Drift(9), pitch = new Drift(3), tune = new Drift(0.25f);

		@Override void fill(float[] out, int n) {
			for (int i = 0; i < n; i++) {
				float w = r.nextFloat() * 2 - 1;
				start = Math.max(0, start - 0.8f / RATE);
				float lv = level.next(), ch = chop.next(), noise = w * (0.16f + 0.16f * lv);
				if (start > 0) noise += w * start * (ch > 0.5f ? 0.55f : 0.1f);
				if (r.nextFloat() < 9f / RATE) hiss = 0.8f;                    // 탁탁 튀는 잡음
				hiss *= 0.985f;
				noise += w * hiss * 0.5f;
				whistle += (float) (2 * Math.PI * (700 + 900 * tune.next()) / RATE);
				noise += (float) Math.sin(whistle) * 0.018f;

				float voice = voice(w);
				if (talk > 0) noise *= 0.55f;
				if (squelch > 0) { squelch--; noise += w * 0.5f; }            // 말이 끝나면 칙
				float x = noise + voice;
				lo += (x - lo) * 0.45f;                                         // 무전기처럼 가운데 높이만 남김
				lo2 += (lo - lo2) * 0.5f;
				hp = 0.84f * (hp + lo2 - hpIn);
				hpIn = lo2;
				out[i] = (float) Math.tanh(hp * 1.5f) * 0.9f;
			}
		}

		private float voice(float w) {
			if (talk <= 0) {
				if (--wait > 0) return 0;
				talk = (int) (RATE * (1.3f + r.nextFloat() * 1.7f));
				f0 = 95 + r.nextFloat() * 75;
				sylLen = 0;
				cut = 0;
				mute = false;
				squelch = RATE / 18;
			}
			if (--talk <= 0) {
				wait = (int) (RATE * (6 + r.nextFloat() * 8));
				squelch = RATE / 9;
				return 0;
			}
			if (syl >= sylLen) {
				syl = 0;
				sylLen = (int) (RATE * (0.11f + r.nextFloat() * 0.12f));
				v = next;
				next = VOWEL[r.nextInt(VOWEL.length)];
			}
			if (--cut <= 0) {                                                  // 군데군데 끊겨서 못 알아들음
				mute = !mute && r.nextFloat() < 0.55f;
				cut = (int) (RATE * (mute ? 0.03f + r.nextFloat() * 0.07f : 0.10f + r.nextFloat() * 0.22f));
			}
			float k = (float) syl++ / sylLen, mix = k * k * (3 - 2 * k);
			glottal += f0 * (0.85f + 0.35f * pitch.next()) / RATE;
			if (glottal >= 1) glottal -= 1;
			float open = glottal < 0.6f ? glottal / 0.6f : (1 - glottal) / 0.4f * -0.6f, env = Math.min(1, k * 7) * Math.min(1, (1 - k) * 4);
			float src = open * env + w * (k < 0.18f ? 0.5f : 0.05f), y = 0;   // 앞쪽의 바람 소리 = 자음
			for (int j = 0; j < 3; j++) y += mouth[j].next(src, v[j] + (next[j] - v[j]) * mix, 80 + j * 50) * (j == 0 ? 0.9f : j == 1 ? 3.2f : 5f);
			low1 += (y - low1) * 0.15f;                                       // 작은 스피커처럼 낮은 소리를 뺌
			y -= low1;
			low2 += (y - low2) * 0.12f;
			y -= low2;
			return mute ? 0 : y * 0.9f;
		}
	}

	/** 별 보는 밤: 풀벌레 몇 마리가 제각각 울고, 물가에 잔물결이 찰랑이고, 바람이 가끔 스침 */
	static final class Night extends Synth {
		volatile float lake;
		private float shore;
		private final float[] hz = new float[5], gap = new float[5], wait = new float[5], loud = new float[5], ph = new float[5];
		private final int[] pulse = new int[5], age = new int[5];
		private final Drift wind = new Drift(0.12f), lap = new Drift(0.45f);
		private float w1, w2, l1, l2, plip, plipHz, plipPh;
		Night() {
			for (int i = 0; i < 5; i++) {
				hz[i] = 3900 + r.nextFloat() * 1300; gap[i] = 0.55f + r.nextFloat() * 0.8f;
				wait[i] = r.nextFloat() * gap[i] * RATE; loud[i] = (i < 2 ? 0.07f : 0.035f) * (0.6f + 0.4f * r.nextFloat());
			}
		}
		@Override void fill(float[] out, int n) {
			for (int k = 0; k < n; k++) {
				float v = 0;
				for (int i = 0; i < 5; i++) {               // 귀뚜라미: 짧은 울림 세 번 → 쉼
					if (pulse[i] == 0 && --wait[i] <= 0) { pulse[i] = 3; age[i] = 0; wait[i] = gap[i] * RATE * (0.85f + 0.3f * r.nextFloat()); }
					if (pulse[i] > 0) {
						int len = RATE * 22 / 1000, a = age[i]++ % (len + RATE * 14 / 1000);
						if (a < len) { float e = (float) Math.sin(Math.PI * a / len); ph[i] += hz[i] / RATE; v += (float) Math.sin(2 * Math.PI * ph[i]) * e * e * loud[i]; }
						if (age[i] >= 3 * (len + RATE * 14 / 1000)) pulse[i] = 0;
					}
				}
				float wn = r.nextFloat() * 2 - 1, ws = wind.next();       // 바람: 아주 낮게 쉬익
				w1 += (wn - w1) * 0.02f; w2 += (w1 - w2) * 0.02f;
				v += w2 * (0.25f + 1.4f * ws * ws * ws);
				float ln = r.nextFloat() * 2 - 1, ls = lap.next();         // 물가: 낮은 찰랑임
				l1 += (ln - l1) * 0.06f; l2 += (l1 - l2) * 0.1f;
				shore += (lake - shore) * 0.0005f;
				v += l2 * (0.10f + 0.35f * ls * ls) * (0.65f + 1.6f * shore);
				if (plip <= 0.001f && r.nextFloat() < 0.6f / RATE) { plip = 0.10f + 0.08f * r.nextFloat(); plipHz = 500 + 500 * r.nextFloat(); plipPh = 0; }   // 가끔 퐁
				if (plip > 0.001f) { plipPh += plipHz / RATE; plipHz *= 1.00012f; v += (float) Math.sin(2 * Math.PI * plipPh) * plip; plip *= 0.9993f; }
				out[k] = v;
			}
		}
	}
}

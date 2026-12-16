package kr.jurumarble.ui.mafia;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** 시체 스킨: 살색인 점만 시간이 지날수록 창백하게 (옷은 거의 그대로). 살색은 그 스킨의 얼굴에서 알아냄 */
final class Pallor {
	private static final int STAGES = 12;
	private final Identifier from, id;
	private NativeImage src;
	private DynamicTexture tex;
	private double cb, cr, lum;
	private int stage;
	private boolean bad;

	Pallor(Identifier from, String name) {
		this.from = from;
		id = Identifier.fromNamespaceAndPath("jurumarble_ui", "pale/" + name.toLowerCase(java.util.Locale.ROOT));
	}

	/** 죽은 지 지난 초 → 그릴 스킨. 15초부터 식기 시작해 100초면 다 식음 */
	Identifier at(double sec) {
		int s = (int) Math.round(Math.max(0, Math.min(1, (sec - 15) / 85)) * STAGES);
		if (s == 0 || bad) return from;
		if (s == stage) return id;
		try {
			if (tex == null) load();
			stage = s;
			paint((double) s / STAGES);
			return id;
		} catch (Exception e) {
			bad = true;
			return from;
		}
	}

	private void load() throws java.io.IOException {
		Minecraft mc = Minecraft.getInstance();
		NativeImage in = mc.getTextureManager().getTexture(from) instanceof DynamicTexture d && d.getPixels() != null ? d.getPixels() : null;
		boolean own = in == null;
		if (own) try (var s = mc.getResourceManager().open(from)) { in = NativeImage.read(s); }
		src = new NativeImage(in.getWidth(), in.getHeight(), false);
		src.copyFrom(in);
		if (own) in.close();
		int w = src.getWidth() / 64;
		java.util.List<double[]> face = new java.util.ArrayList<>();
		for (int y = 12; y < 16; y++) for (int x = 8; x < 16; x++) face.add(ycc(src.getPixel(x * w, y * w)));   // 얼굴 아래 절반
		face.sort(java.util.Comparator.comparingDouble(a -> a[0]));
		double[] m = face.get(face.size() / 2);
		lum = m[0]; cb = m[1]; cr = m[2];
		tex = new DynamicTexture("jurumarble pale " + id.getPath(), src.getWidth(), src.getHeight(), false);
		mc.getTextureManager().register(id, tex);
	}

	private static double[] ycc(int c) {
		double r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255, y = 0.299 * r + 0.587 * g + 0.114 * b;
		return new double[]{y, (b - y) * 0.564, (r - y) * 0.713};
	}

	private void paint(double k) {
		NativeImage out = tex.getPixels();
		for (int y = 0; y < src.getHeight(); y++) for (int x = 0; x < src.getWidth(); x++) {
			int c = src.getPixel(x, y);
			double[] q = ycc(c);
			double d = Math.hypot(q[1] - cb, q[2] - cr) / 15 + Math.abs(q[0] - lum) / 110, skin = Math.max(0, Math.min(1, 1.6 - d)) * k, all = 0.22 * k;
			double l = q[0] + (Math.min(205, q[0] * 0.72 + 62) - q[0]) * skin;             // 핏기 없이 희끄무레하고 푸르스름하게
			int r = mix(c >> 16 & 255, l * 0.93, q[0] * 0.92, skin, all), g = mix(c >> 8 & 255, l * 1.00, q[0] * 0.95, skin, all), b = mix(c & 255, l * 1.05, q[0], skin, all);
			out.setPixel(x, y, c & 0xFF000000 | r << 16 | g << 8 | b);
		}
		tex.upload();
	}

	private static int mix(int v, double pale, double dull, double skin, double all) {
		double a = v + (dull - v) * all;
		return (int) Math.max(0, Math.min(255, a + (pale - a) * Math.min(1, skin * 0.88)));
	}

	void close() {
		if (src != null) src.close();
		if (tex != null) Minecraft.getInstance().getTextureManager().release(id);
	}
}

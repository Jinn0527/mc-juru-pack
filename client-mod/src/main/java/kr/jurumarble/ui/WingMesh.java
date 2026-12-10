package kr.jurumarble.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 블렌더에서 만든 매끈한 날개 한 짝 (리소스팩 아이템 모델은 상자만 되지만 모드는 진짜 메시를 그릴 수 있음).
 * 만드는 법: tools/cosmetics/wing_tex.py (텍스처) + blender_wings2.py (메시). 뿌리가 원점, 바깥 = -x, 위 = +y, 등 뒤 = -z.
 */
final class WingMesh {
	private static final int BRIGHT = 0xF000F0;
	private static final Map<String, WingMesh> ALL = new HashMap<>();

	private final Identifier tex;
	private final boolean fire;
	private float[] v;   // 정점마다 x y z nx ny nz u v
	private int[] color, quads;

	/** "cos_wing_fire" 같은 이름의 메시 (없으면 null) */
	static WingMesh get(String fx) {
		return ALL.computeIfAbsent(fx, k -> {
			WingMesh m = new WingMesh(k.substring("cos_wing_".length()));
			return m;
		}).v == null ? null : ALL.get(fx);
	}

	private WingMesh(String name) {
		tex = Identifier.fromNamespaceAndPath("jurumarble", "textures/wing/" + name + ".png");
		fire = name.equals("fire");
		try (InputStream raw = WingMesh.class.getResourceAsStream("/assets/jurumarble/wing/" + name + ".bin")) {
			if (raw == null) return;
			DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
			int n = in.readInt();
			float[] f = new float[n * 8];
			color = new int[n];
			for (int i = 0; i < n; i++) {
				for (int k = 0; k < 8; k++) f[i * 8 + k] = in.readFloat();
				color[i] = 0xFF000000 | in.readInt();
			}
			quads = new int[in.readInt() * 4];
			for (int i = 0; i < quads.length; i++) quads[i] = in.readInt();
			v = f;
		} catch (Exception e) {
			System.err.println("[jurumarble] 날개 메시 " + name + " 읽기 실패: " + e);
		}
	}

	/**
	 * 앞뒤 양면을 따로 그림 (마크의 양면 재질은 뒷면이 어둡게 나옴). 법선을 위쪽으로 기울여 화사하게, 불꽃은 아예 그늘 없이.
	 * mirror = 왼쪽/오른쪽으로 뒤집어 그리는 짝인지 (면의 앞뒤가 바뀜)
	 */
	void submit(PoseStack pose, SubmitNodeCollector out, int light, float t, boolean mirror) {
		int lit = fire ? BRIGHT : light;
		out.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(tex), (p, vc) -> {
			int n = v.length / 8;
			float[] q = new float[n * 3];
			for (int i = 0; i < n; i++) {
				int o = i * 8;
				float x = v[o], y = v[o + 1], z = v[o + 2], d = -x;
				z -= 0.13f * d * d * (float) Math.sin(t * 0.18f - 1.1f - d * 0.7f);        // 끝이 한 박자 늦게 휘청
				if (fire) {                                                                 // 불꽃 일렁임
					float k = Math.min(1, d * d + Math.max(0, -y)) * 0.022f;
					float y0 = y;
					y += k * (float) Math.sin(t * 0.45f + d * 11 + y0 * 6);
					x += k * (float) Math.cos(t * 0.37f + y0 * 13);
				}
				q[i * 3] = x; q[i * 3 + 1] = y; q[i * 3 + 2] = z;
			}
			for (int f = 0; f < quads.length; f += 4)
				for (int side = 1; side >= -1; side -= 2)
					for (int k = 0; k < 4; k++) {
						int i = quads[f + ((side > 0) == mirror ? k : 3 - k)], o = i * 8;
						vc.addVertex(p, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).setColor(color[i]).setUv(v[o + 6], v[o + 7])
								.setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit);
						float nx = side * v[o + 3], ny = side * v[o + 4] + 0.8f, nz = side * v[o + 5];
						float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
						if (fire || l < 0.05f) vc.setNormal(p, 0, 1, 0); else vc.setNormal(p, nx / l, ny / l, nz / l);
					}
		});
	}
}

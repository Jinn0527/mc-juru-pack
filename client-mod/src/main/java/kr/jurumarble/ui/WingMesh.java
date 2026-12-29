package kr.jurumarble.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * 촘촘한 복셀 날개 한 짝 (허리 튜브도 같은 파일 방식). 칸마다 색·그늘이 정점 색으로 구워져 있음 (만드는 법: tools/cosmetics/voxel_wings.py, voxel_rings.py).
 * 뿌리가 원점, 바깥 = -x, 위 = +y, 등 뒤 = -z.
 */
final class WingMesh {
	private static final int BRIGHT = 0xF000F0;
	private static final RenderType TYPE = RenderTypes.entityCutoutCull(Identifier.fromNamespaceAndPath("jurumarble", "textures/wing/white.png"));
	private static final float JOINT = 0.42f;   // 손목 마디 (여기부터 바깥은 한 박자 늦게 꺾임)
	private static final Map<String, WingMesh> ALL = new HashMap<>();

	private final boolean fire;
	private float[] v;   // 정점마다 x y z (4개씩 사각형)
	private int[] color;

	/** "cos_wing_fire"(날개) / "cos_ring_duck"(허리 튜브) 같은 이름의 모양 (없으면 null) */
	static WingMesh get(String fx) {
		WingMesh m = ALL.computeIfAbsent(fx, k -> new WingMesh(k.startsWith("cos_wing_") ? k.substring("cos_wing_".length()) : k.substring("cos_".length())));
		return m.v == null ? null : m;
	}

	private WingMesh(String name) {
		fire = name.equals("fire");
		try (InputStream raw = WingMesh.class.getResourceAsStream("/assets/jurumarble/wing/" + name + ".bin")) {
			if (raw == null) return;
			DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
			int n = in.readInt();
			float[] f = new float[n * 3];
			color = new int[n];
			for (int i = 0; i < n; i++) {
				for (int k = 0; k < 3; k++) f[i * 3 + k] = in.readFloat();
				color[i] = 0xFF000000 | in.readInt();
			}
			v = f;
		} catch (Exception e) {
			System.err.println("[jurumarble] 날개 " + name + " 읽기 실패: " + e);
		}
	}

	/** 휘지 않고 그대로 (허리 튜브) */
	void submit(PoseStack pose, SubmitNodeCollector out, int light) { submit(pose, out, light, 0, false, 0); }

	/** mirror = 좌우로 뒤집어 그리는 짝 (면의 앞뒤가 바뀜) */
	void submit(PoseStack pose, SubmitNodeCollector out, int light, float t, boolean mirror) { submit(pose, out, light, t, mirror, 0.26f); }

	private void submit(PoseStack pose, SubmitNodeCollector out, int light, float t, boolean mirror, float flex) {
		int lit = fire ? BRIGHT : light;
		float bend = flex * (float) Math.sin(t * 0.18f - 1.1f);
		out.submitCustomGeometry(pose, TYPE, (p, vc) -> {
			// 모든 정점의 법선은 같으므로 좌우 각각의 최종 자세에서 한 번만 변환한다.
			Vector3f normal = p.transformNormal(0, 1, 0, new Vector3f());
			for (int f = 0; f < color.length; f += 4)
				for (int k = 0; k < 4; k++) {
					int i = f + (mirror ? 3 - k : k), o = i * 3;
					float x = v[o], d = -x - JOINT;
					// 그늘은 이미 색에 구워져 있어서 법선은 모두 위로 (어디서 봐도 같은 밝기)
					vc.addVertex(p, x, v[o + 1], d > 0 ? v[o + 2] - bend * d : v[o + 2]).setColor(color[i]).setUv(0.5f, 0.5f)
							.setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit).setNormal(normal.x, normal.y, normal.z);
				}
		});
	}
}

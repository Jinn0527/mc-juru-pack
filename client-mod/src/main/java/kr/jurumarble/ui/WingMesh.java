package kr.jurumarble.ui;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
	private float[] v;   // 공유하는 모서리의 고유 좌표들
	private int[] offset; // 원래 면 순서대로 v 안의 시작 위치
	private int[] color;

	/** "cos_wing_fire"(날개) / "cos_ring_duck"(허리 튜브) 같은 이름의 모양 (없으면 null) */
	static WingMesh get(String fx) {
		WingMesh m = ALL.computeIfAbsent(fx, k -> new WingMesh(k.startsWith("cos_wing_") ? k.substring("cos_wing_".length()) : k.substring("cos_".length())));
		return m.v == null ? null : m;
	}

	private record Corner(float x, float y, float z) {}

	private WingMesh(String name) {
		fire = name.equals("fire");
		try (InputStream raw = WingMesh.class.getResourceAsStream("/assets/jurumarble/wing/" + name + ".bin")) {
			if (raw == null) return;
			DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
			int n = in.readInt();
			Map<Corner, Integer> corners = new HashMap<>();
			offset = new int[n];
			color = new int[n];
			for (int i = 0; i < n; i++) {
				Corner corner = new Corner(in.readFloat(), in.readFloat(), in.readFloat());
				offset[i] = corners.computeIfAbsent(corner, k -> corners.size() * 3);
				color[i] = 0xFF000000 | in.readInt();
			}
			float[] xyz = new float[corners.size() * 3];
			corners.forEach((c, o) -> {
				xyz[o] = c.x;
				xyz[o + 1] = c.y;
				xyz[o + 2] = c.z;
			});
			v = xyz;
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
			// 같은 좌표만 한 번 변환한다. 면마다 다른 색과 좌우 정점 순서는 그대로 둔다.
			float[] xyz = PROJECTED.get().transform(p, v, bend);
			for (int f = 0; f < color.length; f += 4)
				for (int k = 0; k < 4; k++) {
					int i = f + (mirror ? 3 - k : k), o = offset[i];
					vc.addVertex(xyz[o], xyz[o + 1], xyz[o + 2], color[i], 0.5f, 0.5f,
							OverlayTexture.NO_OVERLAY, lit, normal.x, normal.y, normal.z);
				}
		});
	}

	// 제출 시점이 아니라 실제 그리는 스레드에서 현재 자세로 매번 다시 채운다.
	private static final ThreadLocal<Positions> PROJECTED = ThreadLocal.withInitial(Positions::new);

	/** 기존 addVertex(pose, ...)를 통해 바닐라와 Sodium 각각의 좌표 계산 순서를 유지한다. */
	private static final class Positions implements VertexConsumer {
		private float[] xyz = new float[0];
		private int offset;

		float[] transform(PoseStack.Pose p, float[] v, float bend) {
			if (xyz.length < v.length) xyz = new float[v.length];
			offset = 0;
			for (int o = 0; o < v.length; o += 3) {
				float x = v[o], d = -x - JOINT;
				addVertex(p, x, v[o + 1], d > 0 ? v[o + 2] - bend * d : v[o + 2]);
			}
			return xyz;
		}

		@Override public VertexConsumer addVertex(float x, float y, float z) {
			xyz[offset++] = x;
			xyz[offset++] = y;
			xyz[offset++] = z;
			return this;
		}

		@Override public VertexConsumer setColor(int color) { throw new UnsupportedOperationException(); }
		@Override public VertexConsumer setColor(int r, int g, int b, int a) { throw new UnsupportedOperationException(); }
		@Override public VertexConsumer setUv(float u, float v) { throw new UnsupportedOperationException(); }
		@Override public VertexConsumer setUv1(int u, int v) { throw new UnsupportedOperationException(); }
		@Override public VertexConsumer setUv2(int u, int v) { throw new UnsupportedOperationException(); }
		@Override public VertexConsumer setUv3(float u, float v) { throw new UnsupportedOperationException(); }
		@Override public VertexConsumer setNormal(float x, float y, float z) { throw new UnsupportedOperationException(); }
		@Override public VertexConsumer setLineWidth(float width) { throw new UnsupportedOperationException(); }
	}
}

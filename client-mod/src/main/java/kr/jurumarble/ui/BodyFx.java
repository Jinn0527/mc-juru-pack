package kr.jurumarble.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 몸에 붙는 오라 (날개 / 머리 위 별 / 거품) + 허리 튜브. 플레이어 모델의 층으로 그려서 몸과 한 치도 안 떨어짐
 * (예전엔 서버가 디스플레이 엔티티를 매 틱 순간이동시켜서 핑만큼 늦게 따라왔음).
 * 서버 메시지: {"op":"fx","players":{"uuid":"cos_wing_angel" | "drunk_star" | "drunk_bubble", ...}} (목록 전체를 다시 보냄)
 * 허리 튜브는 {"op":"waist","players":{"uuid":"cos_ring_duck", ...}}
 */
final class BodyFx {
	private static final int BRIGHT = 0xF000F0;
	private static final Map<UUID, String> WHO = new HashMap<>();
	private static boolean hasWings;
	private static final Map<UUID, String> WAIST = new HashMap<>();
	private static final Map<String, ItemStack> ITEMS = new HashMap<>();

	static void init() {
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
			if (renderer instanceof AvatarRenderer<?> r) helper.register(new Layer(r));
		});
	}

	static void set(JsonObject players) {
		read(players, WHO);
		hasWings = WHO.values().stream().anyMatch(fx -> fx.startsWith("cos_wing_"));
	}

	static void setWaist(JsonObject players) { read(players, WAIST); }

	private static void read(JsonObject players, Map<UUID, String> to) {
		to.clear();
		for (Map.Entry<String, JsonElement> e : players.entrySet()) {
			try { to.put(UUID.fromString(e.getKey()), e.getValue().getAsString()); } catch (Exception ignored) { }
		}
	}

	/** WingTrail에서 매 틱 목록을 복사하지 않고 현재 장착 정보를 조회한다. */
	static boolean hasWings() { return hasWings; }

	static String wing(UUID id) {
		String fx = WHO.get(id);
		return fx != null && fx.startsWith("cos_wing_") ? fx : null;
	}

	private static final class Layer extends RenderLayer<AvatarRenderState, PlayerModel> {
		Layer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) { super(parent); }

		@Override
		public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState st, float yRot, float xRot) {
			Minecraft mc = Minecraft.getInstance();
			if (Afterimage.tint != 0 || mc.level == null) return;
			Tweak.Preview pv = Tweak.preview(st);
			String fx, ring, aura = null;
			if (pv != null) { fx = pv.fx(); ring = pv.waist(); if (Aura.has(fx)) { aura = fx; fx = null; } }
			else {
				if (WHO.isEmpty() && WAIST.isEmpty() && Aura.WHO.isEmpty() || st.isInvisible || st.isSpectator || !(mc.level.getEntity(st.id) instanceof Player p) || kr.jurumarble.ui.mafia.Torch.plain(p)) return;
				fx = WHO.get(p.getUUID());
				ring = WAIST.get(p.getUUID());
				aura = Aura.WHO.get(p.getUUID());
			}
			if (aura != null) Aura.submit(pose, out, getParentModel(), aura, st.ageInTicks, st.id, pv != null);
			if (ring != null) ring(pose, out, light, st, ring);
			if (fx == null) return;
			float[] tw = Tweak.of(st, fx);
			boolean wing = fx.startsWith("cos_wing_");
			WingMesh mesh = wing ? WingMesh.get(fx) : null;
			// 복셀 날개가 있으면 아이템 모델은 그리지 않는다. 없을 때만 대체 모델을 준비한다.
			ItemStackRenderState item = mesh == null ? resolveItem(mc, fx) : null;
			float t = st.ageInTicks;
			pose.pushPose();
			getParentModel().root().translateAndRotate(pose);
			if (wing) wings(pose, out, light, st, mesh, item, t, tw);
			else {
				var h = getParentModel().head;
				pose.translate(h.x / 16f, h.y / 16f, h.z / 16f);   // 목 위치만 따라감 (고개 방향은 안 따라감)
				if (tw != null) { Tweak.move(pose, tw); pose.scale(tw[3], tw[3], tw[3]); }
				pose.rotate(Axis.XP.rotationDegrees(180));          // 모델 좌표(아래가 +y) → 위가 +y, 앞이 +z
				if (fx.equals("drunk_star")) stars(pose, out, item, t); else bubbles(pose, out, item, t, st.id);
			}
			pose.popPose();
		}

		private static ItemStackRenderState resolveItem(Minecraft mc, String fx) {
			ItemStack stack = ITEMS.computeIfAbsent(fx, k -> {
				ItemStack s = new ItemStack(Items.PAPER);
				s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("jurumarble", k));
				return s;
			});
			ItemStackRenderState item = new ItemStackRenderState();
			mc.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.NONE, mc.level, null, 0);
			return item;
		}

		/** 허리에 낀 튜브. 걸으면 몸 위에서 살짝 통통 튐 */
		private void ring(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState st, String key) {
			WingMesh mesh = WingMesh.get(key);
			if (mesh == null) return;
			float[] tw = Tweak.of(st, key);
			float sway = (float) Math.sin(st.walkAnimationPos * 0.6662f);
			float sp = Math.min(1, st.walkAnimationSpeed), hop = Math.abs(sway) * sp;
			pose.pushPose();
			getParentModel().root().translateAndRotate(pose);
			getParentModel().body.translateAndRotate(pose);
			if (tw != null) Tweak.move(pose, tw);
			pose.translate(0, (10f - hop) / 16f, 0);            // 허리 높이 (모델 좌표는 아래가 +y)
			pose.rotate(Axis.ZP.rotation(sway * 0.07f * sp));
			pose.rotate(Axis.XP.rotationDegrees(180));
			if (tw != null) pose.scale(tw[3], tw[3], tw[3]);
			mesh.submit(pose, out, light);
			pose.popPose();
		}

		/** 등(몸통)에 붙어 몸이 숙이면 같이 숙임. 한 짝 모델을 좌우로 뒤집어 두 번.
		 *  촘촘한 복셀(WingMesh)가 있으면 그걸, 없으면 리소스팩의 상자 모델을 그림 */
		private void wings(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState st, WingMesh mesh, ItemStackRenderState item, float t, float[] tw) {
			getParentModel().body.translateAndRotate(pose);
			if (tw != null) Tweak.move(pose, tw);
			pose.rotate(Axis.XP.rotationDegrees(180));
			pose.translate(0, -0.2f, -0.3f);   // 어깨뼈 바로 뒤
			pose.scale(1.0667f, 1.0667f, 1.0667f);   // 플레이어 모델이 0.9375 배라 되돌림
			if (tw != null) pose.scale(tw[3], tw[3], tw[3]);
			float open = 0.5f + 0.22f * (float) Math.sin(t * 0.18f);
			for (int s = 1; s >= -1; s -= 2) {
				pose.pushPose();
				pose.rotate(Axis.YP.rotation(-s * open));   // 날개 끝이 등 뒤로 젖혀지게
				pose.scale(s, 1, 1);
				if (mesh != null) mesh.submit(pose, out, light, t, s < 0);
				else {
					pose.rotate(Axis.YP.rotationDegrees(180));
					item.submit(pose, out, light, OverlayTexture.NO_OVERLAY, st.outlineColor);
				}
				pose.popPose();
			}
		}

		private static void stars(PoseStack pose, SubmitNodeCollector out, ItemStackRenderState item, float t) {
			for (int i = 0; i < 3; i++) {
				double a = t * 0.15 + i * Math.PI * 2 / 3;
				pose.pushPose();
				pose.translate((float) Math.cos(a) * 0.55f, 0.85f + (float) Math.sin(t * 0.3 + i * 2) * 0.06f, (float) Math.sin(a) * 0.55f);
				pose.rotate(Axis.YP.rotation((float) (-a + t * 0.25)));
				pose.scale(0.42f, 0.42f, 0.42f);
				item.submit(pose, out, BRIGHT, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
		}

		/** 머리 둘레에서 퐁퐁 올라오는 거품 (자리는 번호와 몇 번째 거품인지로 정함) */
		private static void bubbles(PoseStack pose, SubmitNodeCollector out, ItemStackRenderState item, float t, int seed) {
			Random r = new Random(0L);
			for (int i = 0; i < 5; i++) {
				float life = t / 34f + i / 5f;
				int n = (int) Math.floor(life);
				float u = life - n;
				r.setSeed(seed * 31L + n * 97L + i);
				r.nextInt();
				float x = r.nextFloat() * 0.8f - 0.4f, z = r.nextFloat() * 0.8f - 0.4f, size = (0.18f + r.nextFloat() * 0.14f) * (1 + 0.4f * u);
				if (u > 0.9f) size *= (1 - u) * 10;   // 끝에서 톡 작아짐
				pose.pushPose();
				pose.translate(x, 0.45f + u * 1.2f, z);
				pose.rotate(Axis.YP.rotation(t * 0.05f + i));
				pose.scale(size, size, size);
				item.submit(pose, out, BRIGHT, OverlayTexture.NO_OVERLAY, 0);
				pose.popPose();
			}
		}
	}

	private BodyFx() { }
}

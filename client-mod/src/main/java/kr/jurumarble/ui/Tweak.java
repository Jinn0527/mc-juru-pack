package kr.jurumarble.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 사람마다 다르게 조절한 치장템 위치·크기. 값은 {왼쪽, 위, 앞, 크기} (앞 셋은 모델 픽셀 = 1/16 블록).
 * 서버 메시지: {"op":"tweak","players":{"uuid":{"cos_mask":[0,1.5,0,1.1], ...}}} (목록 전체를 다시 보냄)
 */
public final class Tweak {
	private static final Map<UUID, Map<String, float[]>> ALL = new HashMap<>();
	private static final Map<String, ItemStack> ITEMS = new HashMap<>();

	/** 창 안 미리보기 캐릭터 (월드의 나와 다른 치장을 입혀 봄) */
	record Preview(ItemStack head, String fx, String waist, Map<String, float[]> tw) {}
	static final RenderStateDataKey<Preview> PREVIEW = RenderStateDataKey.create(() -> "jurumarble preview");

	static void set(JsonObject players) {
		ALL.clear();
		for (Map.Entry<String, JsonElement> e : players.entrySet()) {
			try { ALL.put(UUID.fromString(e.getKey()), read(e.getValue().getAsJsonObject())); } catch (Exception ignored) { }
		}
	}

	static Map<String, float[]> read(JsonObject o) {
		Map<String, float[]> m = new HashMap<>();
		for (Map.Entry<String, JsonElement> e : o.entrySet()) {
			JsonArray a = e.getValue().getAsJsonArray();
			m.put(e.getKey(), new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.get(3).getAsFloat()});
		}
		return m;
	}

	static Preview preview(EntityRenderState st) { return ((FabricRenderState) st).getData(PREVIEW); }

	private static Player player(AvatarRenderState st) {
		Minecraft mc = Minecraft.getInstance();
		return mc.level != null && mc.level.getEntity(st.id) instanceof Player p ? p : null;
	}

	/** 이 사람이 key 치장템에 준 조절값 (없으면 null) */
	public static float[] of(AvatarRenderState st, String key) {
		Preview pv = preview(st);
		if (pv != null) return pv.tw.get(key);
		if (ALL.isEmpty()) return null;
		Player p = player(st);
		Map<String, float[]> m = p == null ? null : ALL.get(p.getUUID());
		return m == null ? null : m.get(key);
	}

	/** jurumarble 아이템 모델 이름 (아니면 null) */
	public static String key(ItemStack s) {
		if (s == null || s.isEmpty()) return null;
		Identifier id = s.get(DataComponents.ITEM_MODEL);
		return id != null && id.getNamespace().equals("jurumarble") ? id.getPath() : null;
	}

	/** 모자/안면/오라를 하나씩 따로, 조절한 자리에 그림. 조절한 게 없으면 false (원래대로 한 덩어리로 그림). pose 는 머리 아이템 자리 */
	public static boolean head(AvatarRenderState st, PoseStack pose, SubmitNodeCollector out, int light, int overlay, int outline) {
		Preview pv = preview(st);
		if (pv == null && ALL.isEmpty()) return false;
		Player p = pv == null ? player(st) : null;
		ItemStack head = pv != null ? pv.head : p == null ? null : p.getItemBySlot(EquipmentSlot.HEAD);
		if (!"cos_head".equals(key(head))) return false;
		var cmd = head.get(DataComponents.CUSTOM_MODEL_DATA);
		if (cmd == null) return false;
		List<String> keys = cmd.strings();
		boolean any = keys.contains("cos_bud");
		for (String k : keys) if (!k.isEmpty() && of(st, k) != null) any = true;
		if (!any) return false;
		Minecraft mc = Minecraft.getInstance();
		for (String k : keys) {
			if (k.isEmpty()) continue;
			ItemStack one = ITEMS.computeIfAbsent(k, x -> {
				ItemStack s = new ItemStack(Items.PAPER);
				s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("jurumarble", x));
				return s;
			});
			ItemStackRenderState item = new ItemStackRenderState();
			mc.getItemModelResolver().updateForTopItem(item, one, ItemDisplayContext.HEAD, mc.level, null, 0);
			float[] v = of(st, k);
			pose.pushPose();
			if (v != null) {
				pose.translate(-v[0] / 10f, v[1] / 10f, -v[2] / 10f);   // 머리 아이템 자리는 모델의 0.625 배, 좌우·앞뒤가 뒤집혀 있음
				var c = item.getModelBoundingBox().getCenter();           // 크기는 그 치장템 한가운데를 기준으로
				pose.translate((float) c.x, (float) c.y, (float) c.z);
				pose.scale(v[3], v[3], v[3]);
				pose.translate((float) -c.x, (float) -c.y, (float) -c.z);
			}
			if ("cos_bud".equals(k)) {
				// Keep the seed rooted and bend the two leaves independently at their stems.
				float walk = Math.min(1, st.walkAnimationSpeed);
				float sway = (float)Math.sin(st.ageInTicks * .105f) * .041f
						+ walk * .18f * (float)Math.sin(st.walkAnimationPos * .72f);
				float jump = p != null && !p.onGround() && !p.getAbilities().flying ?
						(float)Math.clamp(p.getDeltaMovement().y, -.4, .4) : 0;
				pose.translate(0, .4f, 0);
				pose.rotate(new org.joml.Quaternionf().rotationZ(sway));
				pose.scale(1, 1 + jump * .37f, 1);
				pose.translate(0, -.4f, 0);
				for (int side = -1; side <= 1; side++) {
					String part = side == 0 ? "cos_bud_base" : side < 0 ? "cos_bud_left" : "cos_bud_right";
					var partStack = ITEMS.computeIfAbsent(part, x -> {
						var stack = new ItemStack(Items.PAPER);
						stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("jurumarble", x));
						return stack;
					});
					var state = new ItemStackRenderState();
					mc.getItemModelResolver().updateForTopItem(state, partStack, ItemDisplayContext.HEAD, mc.level, null, 0);
					pose.pushPose();
					if (side != 0) {
						pose.translate(0, .73f, 0);
						pose.rotate(new org.joml.Quaternionf().rotationZ(side * ((st.isDiscrete ? -.67f : 0) - jump * .54f
								+ .055f * (float)Math.sin(st.ageInTicks * .16f + side))));
						pose.translate(0, -.73f, 0);
					}
					state.submit(pose, out, light, overlay, outline);
					pose.popPose();
				}
			} else item.submit(pose, out, light, overlay, outline);
			pose.popPose();
		}
		return true;
	}

	/** 모델 좌표(아래가 +y, 앞이 -z)에서 옮김 */
	public static void move(PoseStack pose, float[] v) { pose.translate(v[0] / 16f, -v[1] / 16f, -v[2] / 16f); }

	private Tweak() { }
}

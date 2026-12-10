package kr.jurumarble.ui;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.client.renderer.special.PlayerHeadSpecialRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.List;
import java.util.UUID;

/**
 * 미니 보드판의 말 = 플레이어 머리. 아이템 모델 {"type":"minecraft:special","model":{"type":"jurumarble:board_head","slot":k}}.
 * 그릴 사람은 아이템 custom_model_data 글자 [9+k] 의 UUID (비었으면 안 그림). 스킨은 접속 목록의 프로필 → 없으면 UUID 로 찾음.
 * 머리 그리기는 바닐라 플레이어 머리(PlayerHeadSpecialRenderer)에 맡김.
 */
public record BoardHead(int slot) implements SpecialModelRenderer.Unbaked<PlayerSkinRenderCache.RenderInfo> {
	public static final MapCodec<BoardHead> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.INT.fieldOf("slot").forGetter(BoardHead::slot)).apply(i, BoardHead::new));

	@Override
	public MapCodec<BoardHead> type() { return CODEC; }

	@Override
	public SpecialModelRenderer<PlayerSkinRenderCache.RenderInfo> bake(SpecialModelRenderer.BakingContext ctx) {
		PlayerHeadSpecialRenderer head = new PlayerHeadSpecialRenderer.Unbaked().bake(ctx);
		PlayerSkinRenderCache cache = ctx.playerSkinRenderCache();
		int idx = 9 + slot;
		return new SpecialModelRenderer<>() {
			@Override
			public void submit(PlayerSkinRenderCache.RenderInfo info, com.mojang.blaze3d.vertex.PoseStack pose,
							   net.minecraft.client.renderer.SubmitNodeCollector out, int light, int overlay, boolean glint, int outline) {
				if (info != null) head.submit(info, pose, out, light, overlay, glint, outline);
			}

			@Override
			public void getExtents(java.util.function.Consumer<org.joml.Vector3fc> c) { head.getExtents(c); }

			@Override
			public PlayerSkinRenderCache.RenderInfo extractArgument(ItemStack stack) {
				CustomModelData d = stack.get(DataComponents.CUSTOM_MODEL_DATA);
				if (d == null) return null;
				List<String> s = d.strings();
				if (s.size() <= idx || s.get(idx).isEmpty()) return null;
				UUID u;
				try { u = UUID.fromString(s.get(idx)); } catch (IllegalArgumentException e) { return null; }
				var conn = Minecraft.getInstance().getConnection();
				PlayerInfo pi = conn == null ? null : conn.getPlayerInfo(u);
				return cache.getOrDefault(pi != null ? ResolvableProfile.createResolved(pi.getProfile()) : ResolvableProfile.createUnresolved(u));
			}
		};
	}

	/** 바닐라 특수 모델 목록에 등록 (리소스 읽기 전에) */
	@SuppressWarnings("unchecked")
	static void register() {
		try {
			var f = net.minecraft.client.renderer.special.SpecialModelRenderers.class.getDeclaredField("ID_MAPPER");
			f.setAccessible(true);
			((net.minecraft.util.ExtraCodecs.LateBoundIdMapper<net.minecraft.resources.Identifier, MapCodec<?>>) f.get(null))
					.put(net.minecraft.resources.Identifier.fromNamespaceAndPath("jurumarble", "board_head"), CODEC);
		} catch (Exception e) {
			org.slf4j.LoggerFactory.getLogger("jurumarble_ui").error("board_head 등록 실패", e);
		}
	}
}

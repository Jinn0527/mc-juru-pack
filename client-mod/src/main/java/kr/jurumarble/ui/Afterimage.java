package kr.jurumarble.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * 잔상 치장 (메이플 잔상처럼): 서버가 알려준 플레이어가 움직이는 동안 매 틱 그 순간의 모습(스킨·자세 그대로)을 찍어 두고,
 * 바로 뒤에 겹겹이 다시 그린다. 새것일수록 밝은 분홍·진하게, 오래될수록 보라·흐리게 사라짐.
 * 반투명은 마크가 "투명화인데 나한테는 보이는" 엔티티를 그리는 방식 + 색만 믹스인으로 바꿈 (LivingEntityRendererMixin).
 * 서버 메시지: {"op":"afterimage","players":["uuid",...]} (목록 전체를 다시 보냄)
 */
public final class Afterimage {
	private static final double MOVE = 0.03;   // 한 틱에 이만큼만 움직여도 잔상 (서 있으면 안 생김)
	private static final int LIFE = 7;         // 남아 있는 틱
	private static final int MAX = 120;        // 한꺼번에 최대 개수
	private static final int NEW = 0xFFC8E6, OLD = 0x7A3CC8;   // 새 잔상 색 (밝은 분홍) → 오래된 잔상 색 (보라)

	/** 지금 그리는 잔상 색 (0 이면 잔상 아님). 믹스인이 읽음 */
	public static int tint;

	private record Ghost(LivingEntityRenderState state, double x, double y, double z, int born, boolean mine) {}

	private static final Set<UUID> WHO = new HashSet<>();
	private static final Map<UUID, Vec3> LAST = new HashMap<>();
	private static final List<Ghost> GHOSTS = new ArrayList<>();
	private static int tick;

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Afterimage::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(Afterimage::submit);
	}

	static void set(JsonArray players) {
		WHO.clear();
		for (JsonElement e : players) {
			try { WHO.add(UUID.fromString(e.getAsString())); } catch (Exception ignored) { }
		}
		LAST.keySet().retainAll(WHO);
	}

	private static void tick(Minecraft mc) {
		tick++;
		GHOSTS.removeIf(g -> tick - g.born > LIFE);
		if (mc.level == null) { GHOSTS.clear(); LAST.clear(); return; }
		if (WHO.isEmpty()) return;
		for (Player p : mc.level.players()) {
			UUID id = p.getUUID();
			if (!WHO.contains(id) || kr.jurumarble.ui.mafia.Torch.plain(p) || p.isInvisible() || p.isSpectator()) { LAST.remove(id); continue; }
			Vec3 now = p.position(), last = LAST.get(id);
			if (last == null || last.distanceToSqr(now) > 16) { LAST.put(id, now); continue; }   // 처음이거나 텔레포트
			LAST.put(id, now);
			if (last.distanceToSqr(now) < MOVE * MOVE) continue;
			if (GHOSTS.size() >= MAX) continue;
			EntityRenderState st = mc.getEntityRenderDispatcher().extractEntity(p, 1f);
			if (st instanceof LivingEntityRenderState ls) GHOSTS.add(new Ghost(strip(ls), now.x, now.y, now.z, tick, p == mc.player));
		}
	}

	/** 몸만 반투명으로: 갑옷·손 아이템·머리 치장·이름표·그림자 등은 뺌 */
	private static LivingEntityRenderState strip(LivingEntityRenderState s) {
		s.isInvisible = true;
		s.isInvisibleToPlayer = false;
		s.hasRedOverlay = false;
		s.headItem.clear();
		s.wornHeadType = null;
		s.nameTag = null;
		s.scoreText = null;
		s.outlineColor = 0;
		s.shadowRadius = 0;
		s.shadowPieces.clear();
		if (s instanceof HumanoidRenderState h) {
			h.headEquipment = ItemStack.EMPTY; h.chestEquipment = ItemStack.EMPTY;
			h.legsEquipment = ItemStack.EMPTY; h.feetEquipment = ItemStack.EMPTY;
		}
		if (s instanceof ArmedEntityRenderState a) { a.rightHandItemState.clear(); a.leftHandItemState.clear(); }
		if (s instanceof AvatarRenderState av) {
			av.showCape = false;
			av.parrotOnLeftShoulder = null; av.parrotOnRightShoulder = null;
			av.heldOnHead.clear();
		}
		return s;
	}

	private static int mix(int a, int b, float f) {
		int r = (int) ((a >> 16 & 255) * (1 - f) + (b >> 16 & 255) * f);
		int g = (int) ((a >> 8 & 255) * (1 - f) + (b >> 8 & 255) * f);
		int bl = (int) ((a & 255) * (1 - f) + (b & 255) * f);
		return r << 16 | g << 8 | bl;
	}

	private static void submit(LevelRenderContext ctx) {
		if (GHOSTS.isEmpty()) return;
		var cam = ctx.levelState().cameraRenderState;
		Vec3 c = cam.pos;
		var d = Minecraft.getInstance().getEntityRenderDispatcher();
		boolean first = Minecraft.getInstance().options.getCameraType().isFirstPerson();
		float pt = ctx.levelState().worldPartialTicks;
		try {
			for (Ghost g : GHOSTS) {
				if (g.mine && first) continue;                            // 1인칭에서 내 잔상은 화면을 가리니 안 그림
				if (c.distanceToSqr(g.x, g.y + 1, g.z) < 1.5 * 1.5 && first) continue;   // 남의 잔상도 눈앞이면 안 그림
				float age = tick - g.born + pt - 1;          // 방금 찍은 건 몸과 겹치니 1틱 뒤부터 보임
				if (age < 0) continue;
				float f = Math.min(1, age / (LIFE - 1));
				int a = (int) (150 * Math.pow(1 - f, 1.3));
				if (a <= 2) continue;
				tint = a << 24 | mix(NEW, OLD, f);
				d.submit(g.state, cam, g.x - c.x, g.y - c.y, g.z - c.z, ctx.poseStack(), ctx.submitNodeCollector());
			}
		} finally {
			tint = 0;
		}
	}
}

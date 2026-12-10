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
 * 잔상 치장: 서버가 알려준 플레이어가 움직이면 일정 거리마다 그 순간의 모습(스킨·자세 그대로)을 찍어 두고,
 * 잠깐 그 자리에 반투명으로 다시 그린다. 반투명은 마크가 "투명화인데 나한테는 보이는" 엔티티를 그리는 방식 그대로.
 * 서버 메시지: {"op":"afterimage","players":["uuid",...]} (목록 전체를 다시 보냄)
 */
final class Afterimage {
	private static final double STEP = 0.9;    // 이 거리만큼 움직일 때마다 하나
	private static final int LIFE = 10;        // 남아 있는 틱
	private static final int MAX = 60;         // 한꺼번에 최대 개수

	private record Ghost(LivingEntityRenderState state, double x, double y, double z, int born) {}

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
			if (!WHO.contains(id) || p.isInvisible() || p.isSpectator()) { LAST.remove(id); continue; }
			Vec3 now = p.position(), last = LAST.get(id);
			if (last == null || last.distanceToSqr(now) > 16) { LAST.put(id, now); continue; }   // 처음이거나 텔레포트
			double dx = now.x - last.x, dz = now.z - last.z;
			if (dx * dx + dz * dz < STEP * STEP) continue;
			LAST.put(id, now);
			if (GHOSTS.size() >= MAX) continue;
			EntityRenderState st = mc.getEntityRenderDispatcher().extractEntity(p, 1f);
			if (st instanceof LivingEntityRenderState ls) GHOSTS.add(new Ghost(strip(ls), now.x, now.y, now.z, tick));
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

	private static void submit(LevelRenderContext ctx) {
		if (GHOSTS.isEmpty()) return;
		var cam = ctx.levelState().cameraRenderState;
		Vec3 c = cam.pos;
		var d = Minecraft.getInstance().getEntityRenderDispatcher();
		for (Ghost g : GHOSTS)
			d.submit(g.state, cam, g.x - c.x, g.y - c.y, g.z - c.z, ctx.poseStack(), ctx.submitNodeCollector());
	}
}

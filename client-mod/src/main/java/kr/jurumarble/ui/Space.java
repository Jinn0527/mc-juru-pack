package kr.jurumarble.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * 우주 하늘이 보이는 자리인지. 하늘은 juru-luna 모드가 커다란 공으로 그리는데, 안개와 구름이 이 공을 먼 땅으로 알고 아래쪽을 덮어 버림.
 * 그래서 우주에 있는 동안만 안개를 끄고(FogMixin), 셰이더에 시야 거리를 멀리 알려 줌(IrisFarMixin).
 */
public final class Space {
	private Space() {}

	private static final MethodHandle CAMERA = find();

	private static MethodHandle find() {
		try {
			return MethodHandles.publicLookup().findStatic(Class.forName("kr.jurumarble.luna.Hull"), "spaceCamera", MethodType.methodType(boolean.class));
		} catch (ReflectiveOperationException e) { return null; }   // 우주선 모드가 없으면 하늘도 없음
	}

	public static boolean here() {
		if (Minecraft.getInstance().level == null) return false;
        if (SanctuarySky.active() || kr.jurumarble.ui.mafia.Cine.sanctuaryScene()) return true;
        if (CAMERA == null) return false;
		try { return (boolean) CAMERA.invokeExact(); } catch (Throwable e) { return false; }
	}

	/** 하늘 공보다 넉넉히 먼 거리. 배 안에서는 공이 80칸이라 조금만, 밖에서는 배 전체를 감싸서 멀리 */
	public static int far(int before) {
		if (!here()) return before;
		Vec3 p = Minecraft.getInstance().gameRenderer.mainCamera().position();
		boolean inside = p.x >= 2460 && p.x < 2652 && p.z >= -261 && p.z < -149 && p.y >= 292 && p.y < 303;
		return Math.max(before, inside ? 160 : 800);
	}
}

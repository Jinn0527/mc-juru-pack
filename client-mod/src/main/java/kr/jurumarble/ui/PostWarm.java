package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.resources.Identifier;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * 주루마블 화면 효과 셰이더를 리소스 읽은 뒤 (타이틀 화면부터) 한 틱에 하나씩 미리 만들어 둠.
 * (효과마다 첫 프레임 f00 만 → 같은 셰이더 쓰는 나머지 프레임은 PostPipelineShareMixin 으로 같이 씀)
 * 안 해 두면 경기 중 처음 나오는 효과에서 한 번 멈칫함.
 */
public final class PostWarm {
	private static volatile boolean requested = true;
	private static final Deque<Identifier> QUEUE = new ArrayDeque<>();
	private static final boolean ALL = Boolean.getBoolean("jurumarble.warmAll");   // 시험용: 모든 프레임
	private static int total;
	private static long nanos;
	private static int fails;

	private PostWarm() {}

	public static void request() { requested = true; }

	static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(PostWarm::tick);
	}

	private static void tick(Minecraft mc) {
		if (!mc.isGameLoadFinished()) return;
		if (requested) {
			requested = false;
			QUEUE.clear();
			mc.getShaderManager().getAvailablePostEffects()
					.filter(id -> id.getNamespace().equals("jurumarble") && (ALL || id.getPath().endsWith("/f00")))
					.forEach(QUEUE::add);
			total = QUEUE.size();
			nanos = 0;
			fails = 0;
		}
		int n = ALL ? 40 : 1;
		for (int i = 0; i < n; i++) {
			Identifier id = QUEUE.poll();
			if (id == null) return;
			long t0 = System.nanoTime();
			try {
				mc.getShaderManager().getPostChain(id, LevelTargetBundle.MAIN_TARGETS);
			} catch (Throwable t) {
				fails++;
				if (fails <= 3) org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("[PostWarm] {} 만들기 실패", id, t);
			}
			nanos += System.nanoTime() - t0;
			if (QUEUE.isEmpty()) org.slf4j.LoggerFactory.getLogger("jurumarble_ui").info("[PostWarm] 화면 효과 {}개 미리 만듦, 실패 {}개 ({} ms)", total, fails, nanos / 1_000_000);
		}
	}
}

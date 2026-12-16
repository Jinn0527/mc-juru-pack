package kr.jurumarble.ui;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Photon 셰이더의 유색 조명을 처음 한 번만 켜 둠. 그 뒤로는 셰이더 설정 화면에서 끄면 꺼진 채로 남음.
 * 모드팩에 설정 파일을 넣으면 업데이트할 때마다 각자 바꿔 둔 설정을 덮어써서 모드가 함. Iris 가 셰이더를 읽기 전에 불러야 함.
 */
final class ColoredLights {
	private ColoredLights() {}

	static void init() {
		Path dir = FabricLoader.getInstance().getGameDir(), done = FabricLoader.getInstance().getConfigDir().resolve("jurumarble_colored_lights.txt");
		if (Files.exists(done)) return;
		try {
			for (String pack : new String[]{"photon_v1.4.zip", "photon_v1.4_juru.zip"}) {
				Path f = dir.resolve("shaderpacks").resolve(pack + ".txt");
				List<String> l = new ArrayList<>(Files.exists(f) ? Files.readAllLines(f) : List.of());
				l.removeIf(s -> s.startsWith("COLORED_LIGHTS="));
				l.add("COLORED_LIGHTS=true");
				Files.createDirectories(f.getParent());
				Files.write(f, l);
			}
			Files.createDirectories(done.getParent());
			Files.writeString(done, "유색 조명을 처음 한 번 켜 둔 표시. 지우면 다음에 켤 때 다시 켜짐\n");
		} catch (IOException e) {
			org.slf4j.LoggerFactory.getLogger("jurumarble_ui").warn("유색 조명 설정을 못 씀", e);
		}
	}
}

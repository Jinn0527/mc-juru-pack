package kr.jurumarble.ui;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** J 키 = 서버에 /board minigame gui 를 보냄 (서버가 관리자인지 확인하고 창을 띄움). 조작 설정에서 바꿀 수 있음 */
final class AdminKey {
	private static KeyMapping minigame;
	static KeyMapping.Category cat;

	static void init() {
		cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("jurumarble", "main"));
		minigame = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.jurumarble.minigame_menu", InputConstants.KEY_J, cat));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (minigame.consumeClick()) {
				if (mc.player == null || mc.getConnection() == null) continue;
				// 플러그인 채널은 서버 플러그인을 다시 불러오면 끊길 수 있어서, 그냥 명령어로 보냄
				mc.getConnection().sendCommand("board minigame gui");
			}
		});
	}

	private AdminKey() { }
}

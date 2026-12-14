package kr.jurumarble.ui;

import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/** J 키 = 서버에 "미니게임 고르기 창 열어줘" (서버가 관리자인지 확인하고 창을 띄움). 조작 설정에서 바꿀 수 있음 */
final class AdminKey {
	private static KeyMapping minigame;

	static void init() {
		KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("jurumarble", "main"));
		minigame = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.jurumarble.minigame", 74 /* J */, cat));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (minigame.consumeClick()) {
				if (mc.player == null) continue;
				JsonObject o = new JsonObject();
				o.addProperty("op", "key");
				o.addProperty("k", "minigame");
				JuruUi.send(o);
			}
		});
	}

	private AdminKey() { }
}

package kr.jurumarble.ui;

import kr.jurumarble.ui.mafia.CorpseFx;
import kr.jurumarble.ui.mafia.Footprints;
import kr.jurumarble.ui.mafia.MafiaHud;
import kr.jurumarble.ui.mafia.MafiaShow;
import kr.jurumarble.ui.mafia.MeetingScreen;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.nio.charset.StandardCharsets;

/**
 * 서버(주루마블 플러그인)가 jurumarble:ui 채널로 창 모양(JSON)을 보내면 그 창을 그린다.
 * 클릭은 단추 id 만 같은 채널로 돌려보낸다. 판정은 늘 서버가 한다.
 */
public class JuruUi implements ClientModInitializer {

	/** 채널 하나에 JSON 글자 그대로 (서버 플러그인 메시지와 바이트 그대로 맞음) */
	public record Msg(String json) implements CustomPacketPayload {
		public static final Type<Msg> TYPE = new Type<>(net.minecraft.resources.Identifier.fromNamespaceAndPath("jurumarble", "ui"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Msg> CODEC = StreamCodec.of(
				(buf, m) -> buf.writeBytes(m.json.getBytes(StandardCharsets.UTF_8)),
				buf -> {
					byte[] b = new byte[buf.readableBytes()];
					buf.readBytes(b);
					return new Msg(new String(b, StandardCharsets.UTF_8));
				});

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	@Override
	public void onInitializeClient() {
		Sprouts.init();
		ColoredLights.init();
		Afterimage.init();
		TrashDrag.init();
		BoardHead.register();
		BodyFx.init();
		WingTrail.init();
		SanctuarySky.init();
		Music.init();
		BoardHud.init();
		CurlingHud.init();
		ArcheryHud.init();
		AdminKey.init();
		Album.init();
		GlassHud.init();
		TaskHud.init();
		SulHud.init();
		MafiaHud.init();
		CamScreen.register();
		PostWarm.init();
		MidnightShow.init();
		PayloadTypeRegistry.clientboundPlay().register(Msg.TYPE, Msg.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Msg.TYPE, Msg.CODEC);
		ClientPlayNetworking.registerGlobalReceiver(Msg.TYPE, (msg, ctx) -> ctx.client().execute(() -> handle(msg.json())));
		// 서버가 채널을 열었다고 알려주면 "모드 있어요" 인사 → 서버가 모드 유무를 확실히 앎
		net.fabricmc.fabric.api.client.networking.v1.ServerboundPlayChannelEvents.REGISTER.register((h, sender, mc, ids) -> {
			if (ids.contains(Msg.TYPE.id())) {
				JsonObject o = new JsonObject();
				o.addProperty("op", "hello");
				o.addProperty("ver", net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("jurumarble_ui")
						.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("0"));   // 빌드 버전을 그대로 (손으로 안 올려도 됨)
				sender.sendPacket(new Msg(o.toString()));
			}
		});
	}

	private static void handle(String json) {
		try {
			handle0(json);
		} catch (Throwable t) {
			org.slf4j.LoggerFactory.getLogger("jurumarble_ui").error("창 메시지 처리 실패: " + json, t);
		}
	}

	private static void handle0(String json) {
		JsonObject o = JsonParser.parseString(json).getAsJsonObject();
		Minecraft mc = Minecraft.getInstance();
		String op = o.has("op") ? o.get("op").getAsString() : "open";
		// 회의 화면은 다른 창이 열려 있으면 시작하지 않는다.
		if ("meet".equals(op) && mc.gui.screen() instanceof BoardScreen board) board.onClose();
		switch (op) {
			case "open" -> {
				if (mc.gui.screen() instanceof UiScreen s && s.windowId().equals(o.get("id").getAsString())) s.update(o);
				else mc.gui.setScreen(new UiScreen(o));
			}
			case "close" -> { if (mc.gui.screen() instanceof UiScreen) mc.gui.setScreen(null); }
			case "mission" -> MissionScreen.open(o);
			case "mission_close" -> { if (mc.gui.screen() instanceof MissionScreen || mc.gui.screen() instanceof CamScreen) mc.gui.setScreen(null); }
			case "rooms" -> MissionScreen.rooms(o);
			case "mission_other" -> MissionScreen.other(o);
			case "maf" -> MafiaHud.set(o);
			case "meet" -> MeetingScreen.set(o);
			case "show" -> MafiaShow.play(o);
			case "sky_intro" -> kr.jurumarble.ui.mafia.StarShow.intro(o.get("ticks").getAsInt());
			case "sky_prepare" -> kr.jurumarble.ui.mafia.Cine.prepareStars();
			case "sky" -> kr.jurumarble.ui.mafia.StarShow.set(o);
			case "coaster" -> kr.jurumarble.ui.mafia.CoasterShow.set(o);
			case "corpse" -> CorpseFx.add(o);
			case "vent" -> kr.jurumarble.ui.mafia.Vents.set(o);
			case "step" -> Footprints.add(o);
			case "knife" -> kr.jurumarble.ui.mafia.Torch.knife(java.util.UUID.fromString(o.get("u").getAsString()));
			case "corpse_clear" -> CorpseFx.clear(o.has("all"));
			case "cams" -> CamScreen.open(o);
			case "tasks" -> TaskHud.set(o);
			case "fx" -> BodyFx.set(o.getAsJsonObject("players"));
			case "aura" -> Aura.set(o.getAsJsonObject("players"));
			case "waist" -> BodyFx.setWaist(o.getAsJsonObject("players"));
			case "tweak" -> Tweak.set(o.getAsJsonObject("players"));
			case "board" -> BoardHud.set(o.get("text").getAsString());
			case "board_detail" -> BoardScreen.receive(o);
			case "curling" -> CurlingHud.set(o);
			case "archery" -> ArcheryHud.set(o);
			case "sul" -> SulHud.set(o);
			case "afterimage" -> Afterimage.set(o.getAsJsonArray("players"));
			case "title" -> TitleFx.set(o.getAsJsonObject("players"));
			default -> { }
		}
	}

	/** 서버로 보냄 */
	public static void send(JsonObject o) {
		if (ClientPlayNetworking.canSend(Msg.TYPE)) ClientPlayNetworking.send(new Msg(o.toString()));
	}
}

package kr.jurumarble.ui;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

import javax.sound.sampled.AudioFormat;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 연출 음악 (새해 이벤트). 곡은 공개 리소스팩에 없고, 서버(BoardGame)가 처음 한 번 조각내 보내 주면
 * .minecraft/jurumarble/music/<id>-<sha1>.ogg 로 저장해 두고 씀. 서버 쪽 설명은 BoardGame 의 music/Music.java.
 * 틀면 화면 전환(차원 이동)으로 소리가 끊겨도 그 자리부터 이어서 다시 틂.
 */
public final class Music {
	private Music() {}

	private record Msg(byte[] b) implements CustomPacketPayload {
		static final Type<Msg> ID = new Type<>(Identifier.fromNamespaceAndPath("juru", "music"));
		public Type<Msg> type() { return ID; }
		void write(FriendlyByteBuf buf) { buf.writeBytes(b); }
		static Msg read(FriendlyByteBuf buf) { byte[] b = new byte[buf.readableBytes()]; buf.readBytes(b); return new Msg(b); }
	}

	private record Need(String id) implements CustomPacketPayload {
		static final Type<Need> ID = new Type<>(Identifier.fromNamespaceAndPath("juru", "music_need"));
		public Type<Need> type() { return ID; }
		void write(FriendlyByteBuf buf) { buf.writeBytes(id.getBytes(StandardCharsets.UTF_8)); }
		static Need read(FriendlyByteBuf buf) { byte[] b = new byte[buf.readableBytes()]; buf.readBytes(b); return new Need(new String(b, StandardCharsets.UTF_8)); }
	}

	private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("jurumarble_ui");
	private static final Map<String, String> offered = new HashMap<>();
	private static final Map<String, byte[]> partial = new HashMap<>();
	private static final Map<String, Integer> got = new HashMap<>();
	private static Song now;
	// 접속 직후 시연을 누르면 이전 음원만 캐시에 남아 있을 수 있다.
	private static final String LAKE = "sanc_blink";
	private record PendingLake(long at, float start, float fade, float volume) {}
	private static PendingLake waiting;
	private static int resumes;   // 소리 장치가 없을 때 계속 다시 틀지 않게

	static void init() {
		SceneSound.init();
		PayloadTypeRegistry.clientboundPlay().register(Msg.ID, CustomPacketPayload.codec(Msg::write, Msg::read));
		PayloadTypeRegistry.serverboundPlay().register(Need.ID, CustomPacketPayload.codec(Need::write, Need::read));
		ClientPlayNetworking.registerGlobalReceiver(Msg.ID, (m, c) -> {
			try { handle(m.b); } catch (Exception e) { LOG.warn("음악 메시지 처리 실패", e); }
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
			waiting = null;
			construction = null;
			offered.clear();
			partial.clear();
			got.clear();
		});
		ClientTickEvents.END_CLIENT_TICK.register(mc -> tick());
	}

	private static Path dir() { return Minecraft.getInstance().gameDirectory.toPath().resolve("jurumarble").resolve("music"); }
	private static Path file(String id, String sha) { return dir().resolve(id + "-" + sha + ".ogg"); }

	private static void handle(byte[] b) throws Exception {
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
		switch (in.readUnsignedByte()) {
			case 0 -> {   // 목록: 없으면 달라고 함
				String id = in.readUTF(), sha = in.readUTF();
				offered.put(id, sha);
				if (!Files.exists(file(id, sha))) ClientPlayNetworking.send(new Need(id));
				else resumeLake(id);
			}
			case 1 -> {   // 조각
				String id = in.readUTF(), sha = in.readUTF();
				int total = in.readInt(), at = in.readInt();
				String key = id + "-" + sha;
				byte[] buf = partial.computeIfAbsent(key, k -> new byte[total]);
				int n = in.read(buf, at, Math.min(total - at, in.available()));
				int sum = got.merge(key, n, Integer::sum);
				if (sum < total) return;
				partial.remove(key); got.remove(key);
				if (!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(buf)).equals(sha)) return;
				Files.createDirectories(dir());
				try (var old = Files.newDirectoryStream(dir(), id + "-*.ogg")) { for (Path p : old) Files.deleteIfExists(p); }
				Files.write(file(id, sha), buf);
				LOG.info("음악 받음: {} ({} 바이트)", id, total);
				resumeLake(id);
			}
			case 2 -> play(in.readUTF(), in.readFloat(), in.readFloat(), in.readFloat());
			case 3 -> stop(in.readFloat());
			default -> {}
		}
	}

	private static Path find(String id) {
		String sha = offered.get(id);
		if (sha != null && Files.exists(file(id, sha))) return file(id, sha);
		if (LAKE.equals(id)) return null;
		try (var all = Files.newDirectoryStream(dir(), id + "-*.ogg")) { for (Path p : all) return p; } catch (IOException ignored) {}
		return null;
	}

	// The construction cue starts nine seconds into the local file. Decode it
	// once during the train so the render/audio threads do no seeking at the cut.
	private record Prepared(Path path, AudioFormat format, byte[] data) {}
	private static CompletableFuture<Prepared> construction;
	private static Prepared prepare(Path path) {
		try (var in = Files.newInputStream(path); var ogg = new JOrbisAudioStream(in)) {
			var format = ogg.getFormat();
			int stride = format.getFrameSize();
			int skip = Math.round(format.getSampleRate() * 9) * stride;
			if (stride <= 0 || skip <= 0 || skip > 4_000_000) return null;
			var pcm = new java.io.ByteArrayOutputStream();
			while (pcm.size() < 16_000_000) {
				var block = ogg.read(65536);
				if (block == null || !block.hasRemaining())
					return pcm.size() == 0 ? null : new Prepared(path, format, pcm.toByteArray());
				int discard = Math.min(block.remaining(), skip);
				skip -= discard;
				block.position(block.position() + discard);
				var bytes = new byte[block.remaining()];
				block.get(bytes);
				pcm.write(bytes);
			}
		} catch (IOException | RuntimeException problem) {
			LOG.warn("성소 건축 음원 준비 실패, 일반 재생으로 전환", problem);
		}
		return null;
	}

	/** 다른 곡이 나오는 중이면 fade 동안 겹쳐서 바뀜 */
	static void play(String id, float start, float fade, float volume) {
		waiting = null;
		Path f = find(id);
		if (f == null && LAKE.equals(id)) {
			waiting = new PendingLake(System.nanoTime(), start, fade, volume);
			return;
		}
		if (f == null) { LOG.info("음악 {} 아직 못 받음", id); return; }
		LOG.info("음악 재생: {} {}초부터", id, start);
		if (now != null) now.fadeOut(Math.max(0.3f, fade));
		resumes = 0;
		now = new Song(f, start, fade, Math.max(0, Math.min(1, volume)));
		if ("sanc_stars_b".equals(id) && start == 9f && construction != null) {
			var data = construction.getNow(null);
			if (data != null && data.path.equals(f)) now.prepared = data;
		}
		construction = null;
		if ("sanc_stars_a".equals(id)) {
			var next = find("sanc_stars_b");
			if (next != null) construction = CompletableFuture.supplyAsync(() -> prepare(next),
					net.minecraft.util.Util.nonCriticalIoPool()).exceptionally(error -> null);
		}
		Minecraft.getInstance().getSoundManager().play(now);
	}

	private static void resumeLake(String id) {
		PendingLake pending = waiting;
		if (pending == null || !LAKE.equals(id)) return;
		waiting = null;
		float offset = pending.start + (System.nanoTime() - pending.at) / 1_000_000_000f;
		if (offset < 84f) play(id, offset, pending.fade, pending.volume);
	}

	static void stop(float fade) {
		construction = null;
		waiting = null;
		if (now != null) now.fadeOut(fade);
		now = null;
	}

	/** 차원 이동·로딩 화면 등으로 끊겼으면 그 자리부터 다시 */
	private static void tick() {
		Song s = now;
		if (s == null || s.ended || s.leaving) return;
		var sm = Minecraft.getInstance().getSoundManager();
		if (sm.isActive(s) || System.currentTimeMillis() - s.born < 300) return;
		if (++resumes > 5) { now = null; return; }
		LOG.info("음악 끊김 → {}초부터 이어서", s.position());
		now = new Song(s.path, s.position(), 0.3f, s.target);
		sm.play(now);
	}

	private static final class Song extends AbstractTickableSoundInstance {
		final Path path;
		Prepared prepared;
		final float start, fadeIn, target;
		final long born = System.currentTimeMillis();
		volatile boolean ended;
		boolean leaving;
		float leaveFrom, leaveLen;
		long leaveAt;

		Song(Path path, float start, float fadeIn, float target) {
			super(SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("jurumarble_ui", "ship.live")), SoundSource.MASTER, RandomSource.create());
			this.path = path; this.start = start; this.fadeIn = fadeIn; this.target = target;
			looping = false;
			relative = true;
			attenuation = SoundInstance.Attenuation.NONE;
			pitch = 1;
			volume = fadeIn > 0 ? 0.001f : target;
		}

		float position() { return start + (System.currentTimeMillis() - born) / 1000f; }

		void fadeOut(float sec) {
			if (leaving) return;
			leaving = true; leaveFrom = volume; leaveLen = Math.max(0.05f, sec); leaveAt = System.currentTimeMillis();
		}

		// Keep the envelope independent of the slider, even while fading out or resuming.
		@Override public float getVolume() { return CutsceneVolume.scale(super.getVolume()); }

		@Override public boolean canStartSilent() { return true; }

		@Override public void tick() {
			float t = (System.currentTimeMillis() - born) / 1000f;
			if (leaving) {
				float k = (System.currentTimeMillis() - leaveAt) / 1000f / leaveLen;
				if (k >= 1) { stop(); return; }
				volume = Math.max(0.001f, leaveFrom * (1 - k));
			} else volume = Math.max(0.001f, fadeIn > 0 ? target * Math.min(1, t / fadeIn) : target);
		}

		@Override public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary lib, Identifier id, boolean repeat) {
			var ready = prepared;
			prepared = null;
			if (ready != null) {
				LOG.info("성소 건축 음원 사전 준비 완료");
				return CompletableFuture.completedFuture(new AudioStream() {
					private int offset;
					@Override public AudioFormat getFormat() { return ready.format; }
					@Override public ByteBuffer read(int size) {
						int count = Math.min(size, ready.data.length - offset);
						if (count <= 0) { ended = true; return null; }
						var out = ByteBuffer.allocateDirect(count);
						out.put(ready.data, offset, count);
						offset += count;
						return out.flip();
					}
					@Override public void close() {}
				});
			}
			return CompletableFuture.supplyAsync(() -> {
				try {
					JOrbisAudioStream ogg = new JOrbisAudioStream(Files.newInputStream(path));
					AudioFormat fmt = ogg.getFormat();
					long skip = (long) (Math.max(0, start) * fmt.getSampleRate()) * fmt.getChannels();
					long[] done = {0};
					while (done[0] < skip && ogg.readChunk(v -> done[0]++)) { }
					return new AudioStream() {
						@Override public AudioFormat getFormat() { return fmt; }
						@Override public ByteBuffer read(int size) throws IOException {
							ByteBuffer b = ogg.read(size);
							if (b == null || !b.hasRemaining()) ended = true;
							return b;
						}
						@Override public void close() throws IOException { ogg.close(); }
					};
				} catch (IOException e) { throw new RuntimeException(e); }
			}, net.minecraft.util.Util.nonCriticalIoPool());
		}
	}
}

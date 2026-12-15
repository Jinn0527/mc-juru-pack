package kr.jurumarble.ui.mixin;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.ByteBuffer;

/**
 * Dream Displays 1.10.12 의 영상 변환은 "섞기"와 "쓰기 막기" 설정을 첫 번째 칸 값 하나로 되돌림.
 * 셰이더는 칸(최대 8개)마다 다르게 쓰기 때문에 색·법선을 담은 칸이 섞여서 땅과 나무 색이 깨졌음 → 칸마다 기억했다가 그대로 되돌림.
 */
@Pseudo
@Mixin(targets = "com.dreamdisplays.platform.client.render.texture.YuvConversionPass", remap = false)
abstract class DisplayStateMixin {
	@Unique private static final int JURU_N = 8;
	@Unique private static final boolean[] juru$blend = new boolean[JURU_N];
	@Unique private static final byte[] juru$mask = new byte[JURU_N * 4];

	@Inject(method = "convert", at = @At("HEAD"), require = 0, remap = false)
	private void jurumarble$save(CallbackInfoReturnable<Boolean> cir) {
		try (MemoryStack st = MemoryStack.stackPush()) {
			ByteBuffer b = st.malloc(4);
			for (int i = 0; i < JURU_N; i++) {
				juru$blend[i] = GL30.glIsEnabledi(GL11.GL_BLEND, i);
				GL30.glGetBooleani_v(GL11.GL_COLOR_WRITEMASK, i, b);
				b.get(0, juru$mask, i * 4, 4);
			}
		}
	}

	@Inject(method = "convert", at = @At("RETURN"), require = 0, remap = false)
	private void jurumarble$restore(CallbackInfoReturnable<Boolean> cir) {
		for (int i = 0; i < JURU_N; i++) {
			if (juru$blend[i]) GL30.glEnablei(GL11.GL_BLEND, i); else GL30.glDisablei(GL11.GL_BLEND, i);
			int k = i * 4;
			GL30.glColorMaski(i, juru$mask[k] != 0, juru$mask[k + 1] != 0, juru$mask[k + 2] != 0, juru$mask[k + 3] != 0);
		}
	}
}

package kr.jurumarble.ui.mixin;

import kr.jurumarble.ui.PostWarm;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 리소스팩을 다시 읽으면 셰이더 캐시가 비워짐 → 화면 효과 셰이더 미리 만들기 다시 */
@Mixin(ShaderManager.class)
abstract class ShaderReloadMixin {
	@Inject(method = "apply", at = @At("TAIL"))
	private void jurumarble$afterReload(CallbackInfo ci) {
		PostWarm.request();
	}

    // Patch the loaded terrain stages so the normal lightmap, fog and OIT paths stay intact.
    @ModifyVariable(method="loadShader", at=@At("STORE"), ordinal=0)
    private static String juru$veil(String src, Identifier id) {
        if (!id.getNamespace().equals("minecraft")) return src;
        String main = "void main() {";
        return switch (id.getPath()) {
            case "shaders/core/terrain.vsh" -> src.replace(main, """
                layout(location = 5) out vec3 juruWorld;
                void main() {
                    juruWorld = Position + vec3(ChunkPosition);
                """);
            case "shaders/core/terrain.fsh" -> src.replace(main, """
                layout(location = 5) in vec3 juruWorld;
                void main() {
                """).replace("#ifdef ALPHA_CUTOUT", """
                if (MenuBlurRadius <= -10000) {
                    vec3 p = juruWorld - vec3(0.,168.,18.);
                    """ + kr.jurumarble.ui.PhotonReveal.SUPPORT + """
                    if (!juruBase && p.y > 2.001 && max(abs(p.x),abs(p.z)) < 45.01) {
                        float t = float(-MenuBlurRadius-10000) * .001;
                        float h = clamp((t-68.)/92.,0.,1.);
                        float wave = .47*sin(.31*p.x+.16*p.z+.09*t)
                                   + .29*sin(.44*p.z-.14*p.x-.065*t);
                        float d = 1.0 + 38.5*h + wave - p.y;
                        if (d < 0.) discard;
                        float rim = 1.-smoothstep(.0,.42,d);
                        float halo = exp(-1.35*d);
                        vec3 cell = floor(p*10.);
                        float seed = fract(sin(dot(cell,vec3(17.7,57.1,113.3)))*4391.7);
                        float grain = smoothstep(.89,.99,seed)*halo;
                        color.rgb = mix(color.rgb,vec3(1.,.62,.16),.87*halo)
                                  + vec3(1.,.83,.43)*(rim+.95*grain);
                    }
                }
                #ifdef ALPHA_CUTOUT""");
            default -> src;
        };
    }
}

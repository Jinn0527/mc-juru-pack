package kr.jurumarble.ui.mixin;

import java.util.function.BooleanSupplier;
import kr.jurumarble.ui.Space;
import kr.jurumarble.ui.SanctuarySky;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.CommonUniforms",remap=false)
abstract class IrisSkyMixin {
    // Keep Iris optional. Register the flag with each shader program, never reload it on entry.
    @Inject(method="addNonDynamicUniforms",at=@At("RETURN"),require=0,remap=false)
    private static void juru$sky(@Coerce Object holder,@Coerce Object ids,@Coerce Object pack,
                                 @Coerce Object frame,CallbackInfo ci) {
        try {
            Class<?> h=Class.forName("net.irisshaders.iris.gl.uniform.UniformHolder");
            Class<?> f=Class.forName("net.irisshaders.iris.gl.uniform.UniformUpdateFrequency");
            h.getMethod("uniform1b",f,String.class,BooleanSupplier.class).invoke(holder,
                f.getField("PER_FRAME").get(null),"juruClearSky",(BooleanSupplier)Space::here);
            h.getMethod("uniform1b",f,String.class,BooleanSupplier.class).invoke(holder,
                f.getField("PER_FRAME").get(null),"juruSanctuary",(BooleanSupplier)SanctuarySky::shadowFree);
        } catch (ReflectiveOperationException ignored) {
            // Unsupported Iris API: the GLSL bool remains false.
        }
    }
}

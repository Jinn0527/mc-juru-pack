package kr.jurumarble.luna.mixin;

import kr.jurumarble.luna.Hull;
import net.irisshaders.iris.Iris;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="net.irisshaders.iris.uniforms.CameraUniforms$CameraPositionTracker",remap=false)
public abstract class PhotonAltitude {
    // Photon traces volumetric clouds using eyeAltitude independently of vanilla.
    // Keep their lowest layer beyond the 80-block cabin sky, without moving the camera.
    @Inject(method="getCurrentCameraPositionY()D",at=@At("HEAD"),cancellable=true,require=0)
    private void luna$cloudAltitude(CallbackInfoReturnable<Double> ci){
        if(!Hull.spaceCamera())return;
        String name=Iris.getCurrentPackName();
        if(name!=null && name.regionMatches(true,0,"photon",0,6))ci.setReturnValue(0.0);
    }
}

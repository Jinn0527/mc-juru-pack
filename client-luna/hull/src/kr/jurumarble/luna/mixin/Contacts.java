package kr.jurumarble.luna.mixin;
import kr.jurumarble.luna.Hull;
import java.util.List;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityGetter.class)
public interface Contacts {
    @Inject(method="getEntityCollisions",at=@At("RETURN"),cancellable=true)
    private void juruLunaCollisions(Entity who,AABB box,CallbackInfoReturnable<List<VoxelShape>> result) {
        if(this instanceof Level level && Hull.active(level) && (who==null || !who.isSpectator())) {
            var before=result.getReturnValue();
            var after=Hull.contacts(box,before);
            if(after!=before)result.setReturnValue(after);
        }
    }
}

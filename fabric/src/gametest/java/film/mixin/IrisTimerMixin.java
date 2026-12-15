package film.mixin;

import film.Rec;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Shader time (waving leaves, water, clouds) follows the film's clock, not the wall clock. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.SystemTimeUniforms$Timer", remap = false)
public abstract class IrisTimerMixin {
    @ModifyVariable(method = "beginFrame", at = @At("HEAD"), argsOnly = true, remap = false)
    private long film$time(long nanos) {
        return Rec.clock ? Rec.nanos() : nanos;
    }
}

package film.mixin;

import film.Cam;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private int matrixPropertiesDirty;
    @Shadow private boolean detached;
    @Shadow protected abstract void setRotation(float yRot, float xRot);
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void film$pose(float partial, CallbackInfo ci) {
        Cam c = Cam.now;
        if (c == null) return;
        setRotation(c.yaw(), c.pitch());
        matrixPropertiesDirty |= 3;
        setPosition(c.x(), c.y(), c.z());
        detached = c.detached();
    }

    @Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
    private void film$fov(float partial, CallbackInfoReturnable<Float> cir) {
        if (Cam.now != null) cir.setReturnValue(Cam.now.fov());
    }
}

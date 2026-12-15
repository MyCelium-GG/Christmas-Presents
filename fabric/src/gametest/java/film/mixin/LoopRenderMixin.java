package film.mixin;

import film.Rec;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While filming, only the frames we ask for are drawn: the game loop's own frames would waste minutes and mix into the shader's frame history. */
@Mixin(Minecraft.class)
public abstract class LoopRenderMixin {
    @Inject(method = "renderFrame", at = @At("HEAD"), cancellable = true)
    private void film$skip(boolean tick, CallbackInfo ci) {
        if (Rec.skipLoop) ci.cancel();
    }
}

package my.celium.org.christmaspresents.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.WritableRegistry;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

/**
 * Vanilla's own renderer list (this copy: 26.4, where renderers live in a client registry keyed
 * like the block entity type).
 */
@Mixin(BlockEntityRenderers.class)
public interface BlockEntityRenderersInvoker {
    @Invoker("register")
    static <T extends BlockEntity, S extends BlockEntityRenderState> void christmaspresents$register(
            WritableRegistry<BlockEntityRendererProvider<?, ?>> registry, BlockEntityType<? extends T> type,
            BlockEntityRendererProvider<T, S> provider) {
        throw new AssertionError();
    }
}

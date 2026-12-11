package my.celium.org.christmaspresents.forge;

import my.celium.org.christmaspresents.ChristmasPresentsMod;
import my.celium.org.christmaspresents.PresentBlockEntity;
import my.celium.org.christmaspresents.client.PresentRenderer;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

/**
 * Registers the present renderer (this copy: 26.4, where renderers live in a client registry
 * named like the block entity type; Forge 26.4 dropped RegisterRenderers and fills that registry
 * through a DeferredRegister).
 */
final class PresentRenderers {
    private static final DeferredRegister<BlockEntityRendererProvider<?, ?>> RENDERERS =
            DeferredRegister.create(ClientRegistries.BLOCK_ENTITY_RENDERER, ChristmasPresentsMod.ID);

    private PresentRenderers() {
    }

    static void register(BusGroup modBus) {
        BlockEntityRendererProvider<PresentBlockEntity, PresentRenderer.State> provider = PresentRenderer::new;
        RENDERERS.register("present", () -> provider);
        RENDERERS.register(modBus);
    }
}

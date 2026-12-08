package my.celium.org.christmaspresents.neoforge;

import my.celium.org.christmaspresents.ChristmasPresentsMod;
import my.celium.org.christmaspresents.PresentBlockEntity;
import my.celium.org.christmaspresents.client.PresentRenderer;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers the present renderer (this copy: 26.4, where renderers live in a client registry
 * named like the block entity type, and NeoForge fills it through a DeferredRegister).
 */
final class PresentRenderers {
    private static final DeferredRegister<BlockEntityRendererProvider<?, ?>> RENDERERS =
            DeferredRegister.create(ClientRegistries.BLOCK_ENTITY_RENDERER, ChristmasPresentsMod.ID);

    private PresentRenderers() {
    }

    static void register(IEventBus modBus) {
        BlockEntityRendererProvider<PresentBlockEntity, PresentRenderer.State> provider = PresentRenderer::new;
        RENDERERS.register("present", () -> provider);
        RENDERERS.register(modBus);
    }
}

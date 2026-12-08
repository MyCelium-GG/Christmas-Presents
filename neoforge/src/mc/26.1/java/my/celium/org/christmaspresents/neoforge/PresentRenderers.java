package my.celium.org.christmaspresents.neoforge;

import my.celium.org.christmaspresents.ChristmasPresentsMod;
import my.celium.org.christmaspresents.client.PresentRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Registers the present renderer (this copy: 26.1, through NeoForge's RegisterRenderers event). */
final class PresentRenderers {
    private PresentRenderers() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(ChristmasPresentsMod.presentEntity(), PresentRenderer::new));
    }
}

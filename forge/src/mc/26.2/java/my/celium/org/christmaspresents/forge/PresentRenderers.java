package my.celium.org.christmaspresents.forge;

import my.celium.org.christmaspresents.ChristmasPresentsMod;
import my.celium.org.christmaspresents.client.PresentRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;

/** Registers the present renderer (this copy: 26.2, through Forge's RegisterRenderers event). */
final class PresentRenderers {
    private PresentRenderers() {
    }

    static void register(@SuppressWarnings("unused") BusGroup modBus) {
        EntityRenderersEvent.RegisterRenderers.BUS.addListener(event ->
                event.registerBlockEntityRenderer(ChristmasPresentsMod.presentEntity(), PresentRenderer::new));
    }
}

package my.celium.org.christmaspresents.forge;

import my.celium.org.client.ClientHooks;
import my.celium.org.christmaspresents.ChristmasPresentsMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.fml.ModLoadingContext;

/** Client-only: the settings screen and the present renderer. A dedicated server never loads this class. */
public final class ClientPresents {
    private ClientPresents() {
    }

    public static void register(BusGroup modBus, ModLoadingContext context) {
        my.celium.org.christmaspresents.client.ChristmasPresentsClient.hooks();
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(
                        (Minecraft minecraft, Screen parent) -> ClientHooks.createConfigScreen(parent, ChristmasPresentsMod.ID)));
        PresentRenderers.register(modBus);
    }
}

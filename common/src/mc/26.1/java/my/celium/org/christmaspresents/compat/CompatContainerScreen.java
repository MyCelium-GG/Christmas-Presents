package my.celium.org.christmaspresents.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

/** A container screen whose drawing hooks have the same shape on every Minecraft line (this copy: 26.1 to 26.3). */
public abstract class CompatContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    protected CompatContainerScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    protected CompatContainerScreen(T menu, Inventory inventory, Component title, int width, int height) {
        super(menu, inventory, title, width, height);
    }

    @Override
    public final void extractRenderState(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        extract(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    public final void extractBackground(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        extractBg(gfx, mouseX, mouseY, partialTick);
    }

    @Override
    protected final void extractLabels(GuiGraphicsExtractor gfx, int mouseX, int mouseY) {
        extractLabelsCompat(gfx, mouseX, mouseY);
    }

    /** Draws the screen; by default the vanilla way. */
    protected void extract(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(gfx, mouseX, mouseY, partialTick);
    }

    /** Draws the background; by default the vanilla one. */
    protected void extractBg(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(gfx, mouseX, mouseY, partialTick);
    }

    /** Draws the labels; by default the vanilla ones. */
    protected void extractLabelsCompat(GuiGraphicsExtractor gfx, int mouseX, int mouseY) {
        super.extractLabels(gfx, mouseX, mouseY);
    }
}

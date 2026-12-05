package my.celium.org.christmaspresents.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** A AbstractWidget whose drawing hook has the same shape on every Minecraft line (this copy: 26.1 to 26.3). */
public abstract class CompatWidget extends AbstractWidget {
    protected CompatWidget(int x, int y, int width, int height, Component message) {
        super(x, y, width, height, message);
    }

    @Override
    protected final void extractWidgetRenderState(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick) {
        extractWidget(gfx, mouseX, mouseY, partialTick);
    }

    /** Draws the abstractwidget. */
    protected abstract void extractWidget(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float partialTick);

    /** Hovered or focused. */
    protected final boolean highlighted() {
        return isHoveredOrFocused();
    }
}

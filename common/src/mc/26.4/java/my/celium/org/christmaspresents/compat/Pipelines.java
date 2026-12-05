package my.celium.org.christmaspresents.compat;

import net.minecraft.client.gui.GuiPipeline;

/** GUI drawing pipelines, which moved from RenderPipelines to GuiPipeline in 26.4 (this copy: 26.4: GuiPipeline). */
public final class Pipelines {
    public static final GuiPipeline TEXTURED = GuiPipeline.TEXTURED;

    private Pipelines() {
    }
}

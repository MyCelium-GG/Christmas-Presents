package my.celium.org.christmaspresents.compat;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;

/** GUI drawing pipelines, which moved from RenderPipelines to GuiPipeline in 26.4 (this copy: 26.3: RenderPipelines). */
public final class Pipelines {
    public static final RenderPipeline TEXTURED = RenderPipelines.GUI_TEXTURED;

    private Pipelines() {
    }
}

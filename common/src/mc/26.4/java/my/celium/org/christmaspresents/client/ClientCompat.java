package my.celium.org.christmaspresents.client;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

/** Client calls that differ between Minecraft 26.1, 26.2 and 26.3 (this copy: 26.3). */
final class ClientCompat {
    private ClientCompat() {
    }

    /** Draws a model part tinted with {@code color} (0xAARRGGBB). */
    static void part(SubmitNodeCollector collector, ModelPart part, PoseStack pose, RenderType renderType, int light,
            int overlay, int color) {
        collector.submitModelPart(part, pose, renderType, light, overlay, null, color);
    }

    static void rotate(PoseStack pose, Quaternionf rotation) {
        pose.rotate(rotation);
    }

    static void setScreen(Minecraft minecraft, Screen screen) {
        minecraft.gui.setScreen(screen);
    }

    static Camera camera(Minecraft minecraft) {
        return minecraft.gameRenderer.mainCamera();
    }

    /** Adds the present's renderer to the client registry (26.4 keeps renderers there). */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void registerPresentRenderer() {
        my.celium.org.christmaspresents.mixin.client.BlockEntityRenderersInvoker.christmaspresents$register(
                (net.minecraft.core.WritableRegistry) net.minecraft.client.core.registries.BuiltInClientRegistries.BLOCK_ENTITY_RENDERER,
                my.celium.org.christmaspresents.ChristmasPresentsMod.presentEntity(), PresentRenderer::new);
    }
}

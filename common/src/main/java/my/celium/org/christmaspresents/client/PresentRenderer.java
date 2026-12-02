package my.celium.org.christmaspresents.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;

import my.celium.org.christmaspresents.ChristmasPresentsMod;
import my.celium.org.christmaspresents.Calendar;
import my.celium.org.christmaspresents.Naughty;
import my.celium.org.christmaspresents.PresentBlock;
import my.celium.org.christmaspresents.PresentBlockEntity;
import my.celium.org.christmaspresents.PresentStyle;
import my.celium.org.christmaspresents.Unwrap;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

/** Draws presents and plays their opening animation. */
public final class PresentRenderer implements BlockEntityRenderer<PresentBlockEntity, PresentRenderer.State> {
    private static final Identifier RIBBON = texture("ribbon");
    private static final Identifier TAG = texture("tag");
    /** Spring steel for the jack-in-the-box, drawn with the ribbon texture. */
    private static final int SPRING_COLOR = 0xFFB8BEC6;
    private static final int COILS = 7;
    /** Player heads by name, so the skin is looked up once and not every frame. */
    private static final Map<String, ItemStack> HEADS = new HashMap<>();

    private final ItemModelResolver items;
    private final Font font;
    private final PresentHands.Arms wideArms;
    private final PresentHands.Arms slimArms;

    public PresentRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
        this.font = context.font();
        this.wideArms = new PresentHands.Arms(context.entityModelSet().bakeLayer(ModelLayers.PLAYER));
        this.slimArms = new PresentHands.Arms(context.entityModelSet().bakeLayer(ModelLayers.PLAYER_SLIM));
    }

    static Identifier texture(String name) {
        return Identifier.fromNamespaceAndPath(ChristmasPresentsMod.ID, "textures/block/present_" + name + ".png");
    }

    /** What one frame needs, copied from the block entity. */
    public static final class State extends BlockEntityRenderState {
        PresentStyle style = PresentStyle.DEFAULT;
        Direction facing = Direction.NORTH;
        float time = -1;
        float wobble = 100;
        boolean mine;
        String to = "";
        Calendar.Lock lock = Calendar.Lock.ANY_TIME;
        Naughty naughty = Naughty.NICE;
        final List<ItemStackRenderState> gifts = new ArrayList<>();
        final ItemStackRenderState jack = new ItemStackRenderState();
        boolean hasJack;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PresentBlockEntity present, State state, float partialTick, Vec3 camera,
            ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(present, state, partialTick, camera, breakProgress);
        state.style = present.style();
        state.facing = present.getBlockState().getValue(PresentBlock.FACING);
        state.time = present.openTime(partialTick);
        state.wobble = present.wobbleTime(partialTick);
        var me = net.minecraft.client.Minecraft.getInstance().player;
        state.mine = me != null && me.getUUID().equals(present.opener());
        state.to = present.to();
        state.lock = present.lock();
        state.naughty = present.naughty();
        state.gifts.clear();
        state.hasJack = state.naughty == Naughty.JACK_IN_THE_BOX && state.time >= Unwrap.APPROACH + Unwrap.JACK_OUT;
        if (state.hasJack) {
            items.updateForTopItem(state.jack, head(present.from()), ItemDisplayContext.GROUND, present.getLevel(), null, 0);
        }
        if (state.time >= Unwrap.GIFTS) {
            int seed = (int) present.getBlockPos().asLong();
            for (ItemStack stack : present.gifts()) {
                if (stack.isEmpty()) {
                    continue;
                }
                ItemStackRenderState gift = new ItemStackRenderState();
                items.updateForTopItem(gift, stack, ItemDisplayContext.GROUND, present.getLevel(), null, seed++);
                state.gifts.add(gift);
            }
            if (state.naughty == Naughty.COAL) {
                ItemStackRenderState coal = new ItemStackRenderState();
                items.updateForTopItem(coal, new ItemStack(Items.COAL), ItemDisplayContext.GROUND, present.getLevel(), null, seed);
                state.gifts.add(coal);
            }
        }
    }

    /** The wrapper's head, for the jack-in-the-box; a plain player head if the name is unknown. */
    private static ItemStack head(String name) {
        return HEADS.computeIfAbsent(name, n -> {
            ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
            if (!n.isEmpty()) {
                stack.set(DataComponents.PROFILE, ResolvableProfile.createUnresolved(n));
            }
            return stack;
        });
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        PresentModel model = PresentModel.of(state.style.shape());
        int light = state.lightCoords;

        float unwrap = state.time < 0 ? -1 : state.time - Unwrap.APPROACH;
        if (state.mine && state.time >= 0) {
            PresentHands.submitArms(pose, collector, state.blockPos, state.style.shape(), state.time, light, wideArms, slimArms);
        }

        pose.pushPose();
        pose.translate(0.5f, 0, 0.5f);
        ClientCompat.rotate(pose, new Quaternionf().rotationY((float) Math.toRadians(-state.facing.toYRot())));
        if (state.wobble < 12) {
            // Turned away: the present shakes, like a decorated pot that was bumped.
            float p = state.wobble / 12f;
            float tilt = (float) Math.sin(p * Math.PI * 4) * 0.12f * (1 - p);
            ClientCompat.rotate(pose, new Quaternionf().rotationZ(tilt));
        }
        pose.pushPose();
        pose.scale(-1, -1, 1);
        model.submit(collector, pose, RenderTypes.entityCutout(texture(state.style.pattern().id())),
                RenderTypes.entityCutout(RIBBON), 0xFF000000 | state.style.paper(), 0xFF000000 | state.style.ribbon(),
                state.style.bow(), unwrap, light);
        boolean showTag = (!state.to.isEmpty() || state.lock != Calendar.Lock.ANY_TIME) && unwrap < 0;
        if (showTag) {
            ClientCompat.part(collector, model.tag, pose, RenderTypes.entityCutout(TAG), light,
                    OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }
        pose.popPose();
        if (showTag) {
            submitTag(state, pose, collector, light);
        }
        submitGifts(state, unwrap, pose, collector, light);
        if (state.hasJack) {
            submitJack(state, unwrap, pose, collector, light);
        }
        pose.popPose();
    }

    /**
     * The tag's writing: the recipient's name, as big as fits, and below it in small red letters
     * the day it may be opened, if the present is locked. The card is 4 pixels tall.
     */
    private void submitTag(State state, PoseStack pose, SubmitNodeCollector collector, int light) {
        PresentStyle.Shape shape = state.style.shape();
        float cardTop = shape.height + 0.5f - shape.lid - 0.4f;
        boolean locked = state.lock != Calendar.Lock.ANY_TIME;
        if (!state.to.isEmpty()) {
            submitLine(Component.literal(state.to), state, pose, collector, light,
                    locked ? cardTop - 1.35f : cardTop - 2, locked ? 0.0085f : 0.011f, 0xFF8E1B1B);
        }
        if (locked) {
            submitLine(Component.translatable("christmaspresents.lock." + state.lock.id() + ".date"), state, pose,
                    collector, light, state.to.isEmpty() ? cardTop - 2 : cardTop - 3.15f, 0.0065f, 0xFFB71C1C);
        }
    }

    /** One line of text centred on the tag at height {@code centre} (pixels), as big as fits up to {@code maxScale}. */
    private void submitLine(Component line, State state, PoseStack pose, SubmitNodeCollector collector, int light,
            float centre, float maxScale, int color) {
        PresentStyle.Shape shape = state.style.shape();
        PresentModel model = PresentModel.of(shape);
        FormattedCharSequence text = line.getVisualOrderText();
        int width = Math.max(1, font.width(text));
        float scale = Math.min(maxScale, (model.tagWidth - 0.8f) / 16f / width);
        pose.pushPose();
        pose.translate(0, centre / 16f, (shape.depth / 2f + 0.47f) / 16f);
        ClientCompat.rotate(pose, new Quaternionf().rotationZ(PresentModel.TAG_TILT));
        pose.scale(scale, -scale, scale);
        collector.submitText(pose, -width / 2f, -font.lineHeight / 2f + 1, text, false, Font.DisplayMode.POLYGON_OFFSET,
                light, color, 0, 0);
        pose.popPose();
    }

    /** The gifts rising out of the open box, spinning. */
    private void submitGifts(State state, float unwrap, PoseStack pose, SubmitNodeCollector collector, int light) {
        int count = state.gifts.size();
        if (count == 0) {
            return;
        }
        float rise = Unwrap.giftRise(unwrap);
        float size = Unwrap.giftScale(unwrap) * 1.6f;
        float spin = Unwrap.giftSpin(unwrap);
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2 / count + spin * 0.3;
            // Around the jack-in-the-box's spring, if there is one.
            float radius = state.hasJack ? 4.8f : count == 1 ? 0 : 3.2f;
            pose.pushPose();
            pose.translate((float) Math.cos(angle) * radius / 16f, (1.5f + rise) / 16f, (float) Math.sin(angle) * radius / 16f);
            ClientCompat.rotate(pose, new Quaternionf().rotationY(spin + i));
            pose.scale(size, size, size);
            state.gifts.get(i).submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    /**
     * The jack-in-the-box: a spring of twisted coils shoots up out of the box with the wrapper's
     * head on top, bounces, sways and settles; it goes away with the paper at the end.
     */
    private void submitJack(State state, float unwrap, PoseStack pose, SubmitNodeCollector collector, int light) {
        float reach = Unwrap.jackReach(unwrap);
        float fade = Unwrap.paperFade(unwrap);
        if (fade <= 0) {
            return;
        }
        pose.pushPose();
        pose.scale(fade, fade, fade);
        for (int i = 0; i < COILS; i++) {
            pose.pushPose();
            pose.translate(0, (1.5f + reach * (i + 1) / (COILS + 1)) / 16f, 0);
            ClientCompat.rotate(pose, new Quaternionf().rotationY(i * 0.4f));
            ClientCompat.part(collector, PresentModel.COIL, pose, RenderTypes.entityCutout(RIBBON), light,
                    OverlayTexture.NO_OVERLAY, SPRING_COLOR);
            pose.popPose();
        }
        pose.translate(0, (1.5f + reach + 3.5f) / 16f, 0);
        ClientCompat.rotate(pose, new Quaternionf().rotationZ(Unwrap.jackSway(unwrap)));
        pose.scale(1.6f, 1.6f, 1.6f);
        state.jack.submit(pose, collector, light, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}

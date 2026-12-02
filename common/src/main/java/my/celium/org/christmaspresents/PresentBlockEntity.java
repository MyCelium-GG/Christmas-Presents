package my.celium.org.christmaspresents;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A present: up to five gifts, its look, who it is for and from, and whether it is wrapped. Once
 * opening starts, {@link #openStart} holds the game time it began; clients play {@link Unwrap}'s
 * animation from it and the server hands out the gifts at the end.
 */
public final class PresentBlockEntity extends BlockEntity implements Container {
    public static final int SIZE = 5;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private PresentStyle style = PresentStyle.DEFAULT;
    private String to = "";
    private String from = "";
    private boolean wrapped;
    private Calendar.Lock lock = Calendar.Lock.ANY_TIME;
    /** The prank, if any. Clients only learn it while it is being wrapped or once opening starts. */
    private Naughty naughty = Naughty.NICE;
    /** Epoch day it may be opened from, fixed when it is wrapped; -1 for any time. */
    private long opensOn = -1;
    private long openStart = -1;
    private UUID opener;
    private long wobbleStart = -100;

    /**
     * Set by the client side: called every client tick while a present is opening, to walk the
     * opener up to it. Null on a dedicated server.
     */
    public static volatile BiConsumer<PresentBlockEntity, Float> openingHook;

    public PresentBlockEntity(BlockPos pos, BlockState state) {
        super(ChristmasPresentsMod.presentEntity(), pos, state);
    }

    public PresentStyle style() {
        // The shape lives in the block state, so the hitbox always matches.
        BlockState state = getBlockState();
        if (state.hasProperty(PresentBlock.SHAPE)) {
            return style.withShape(state.getValue(PresentBlock.SHAPE));
        }
        return style;
    }

    public String to() {
        return to;
    }

    public String from() {
        return from;
    }

    public boolean wrapped() {
        return wrapped;
    }

    public Calendar.Lock lock() {
        return lock;
    }

    public Naughty naughty() {
        return naughty;
    }

    /** Whole days until it may be opened, by the server's date; 0 or less when it may open now. */
    long daysLeft() {
        return wrapped ? Calendar.daysLeft(opensOn, java.time.LocalDate.now()) : 0;
    }

    public boolean opening() {
        return openStart >= 0;
    }

    /** Ticks since opening started, with the partial tick; negative while closed. */
    public float openTime(float partialTick) {
        if (openStart < 0 || level == null) {
            return -1;
        }
        return Math.max(0, level.getGameTime() - openStart + partialTick);
    }

    /** Who is opening this present, or null. */
    public UUID opener() {
        return opener;
    }

    /** Ticks since someone was turned away (the present wobbles), or a large number. */
    public float wobbleTime(float partialTick) {
        return level == null ? 100 : level.getGameTime() - wobbleStart + partialTick;
    }

    public List<ItemStack> gifts() {
        return items;
    }

    // ---- changes made from the wrapping menu (server)

    void setStyle(PresentStyle value, String recipient, Calendar.Lock until, Naughty prank) {
        style = value;
        to = Names.clean(recipient);
        lock = until;
        naughty = prank;
        if (level != null && getBlockState().getValue(PresentBlock.SHAPE) != value.shape()) {
            level.setBlock(worldPosition, getBlockState().setValue(PresentBlock.SHAPE, value.shape()), 3);
        }
        sync();
    }

    void wrap(ServerPlayer player) {
        wrapped = true;
        from = player.getGameProfile().name();
        opensOn = Calendar.opensOn(lock, java.time.LocalDate.now());
        sync();
    }

    void unwrapForEditing() {
        wrapped = false;
        sync();
    }

    boolean isFor(Player player) {
        return to.isEmpty() || to.equalsIgnoreCase(player.getGameProfile().name());
    }

    boolean isFrom(Player player) {
        return from.equalsIgnoreCase(player.getGameProfile().name());
    }

    void startOpening(ServerLevel serverLevel, ServerPlayer player) {
        openStart = serverLevel.getGameTime();
        opener = player.getUUID();
        sync();
        serverLevel.playSound(null, worldPosition, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.0f, 0.7f);
        serverLevel.playSound(null, worldPosition, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 0.6f, 1.4f);
        if (playedNaughty() == Naughty.NICE && !from.isEmpty() && !from.equalsIgnoreCase(player.getGameProfile().name())) {
            player.sendOverlayMessage(Component.translatable("christmaspresents.from_message", from)
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    // ---- ticking

    static void serverTick(Level level, BlockPos pos, BlockState state, PresentBlockEntity present) {
        if (present.openStart < 0 || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        long t = level.getGameTime() - present.openStart;
        if (t == Unwrap.LID_POP) {
            serverLevel.playSound(null, pos, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.BLOCKS, 1.0f, 1.1f);
            present.playPrank(serverLevel);
        } else if (t == Unwrap.GIFTS) {
            serverLevel.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.2f, 1.2f);
        } else if (t >= Unwrap.TICKS) {
            present.finishOpening(serverLevel);
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, PresentBlockEntity present) {
        if (present.openStart < 0) {
            return;
        }
        BiConsumer<PresentBlockEntity, Float> hook = openingHook;
        if (hook != null) {
            hook.accept(present, (float) (level.getGameTime() - present.openStart));
        }
        if (level.getGameTime() - present.openStart != Unwrap.LID_POP) {
            return;
        }
        PresentStyle look = present.style();
        double top = look.shape().height / 16.0 + 0.2;
        for (int i = 0; i < 24; i++) {
            int color = i % 3 == 0 ? look.ribbon() : i % 3 == 1 ? look.paper() : 0xFFFFFF;
            double vx = (level.getRandom().nextDouble() - 0.5) * 0.25;
            double vy = 0.1 + level.getRandom().nextDouble() * 0.25;
            double vz = (level.getRandom().nextDouble() - 0.5) * 0.25;
            level.addParticle(new DustParticleOptions(color, 1.0f), pos.getX() + 0.5, pos.getY() + top,
                    pos.getZ() + 0.5, vx, vy, vz);
        }
        if (present.naughty == Naughty.COAL) {
            for (int i = 0; i < 12; i++) {
                double vx = (level.getRandom().nextDouble() - 0.5) * 0.08;
                double vz = (level.getRandom().nextDouble() - 0.5) * 0.08;
                level.addParticle(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + top, pos.getZ() + 0.5,
                        vx, 0.06 + level.getRandom().nextDouble() * 0.06, vz);
            }
        }
    }

    /** The prank this present plays: none when the server turned naughty presents off. */
    private Naughty playedNaughty() {
        return ChristmasPresentsMod.naughtyPresents() ? naughty : Naughty.NICE;
    }

    /** The lid just popped: a naughty present plays its prank on whoever opens it. */
    private void playPrank(ServerLevel serverLevel) {
        Naughty prank = playedNaughty();
        if (prank == Naughty.NICE) {
            return;
        }
        ChristmasPresentsStats.naughty(prank);
        ServerPlayer player = opener == null ? null
                : serverLevel.getPlayerByUUID(opener) instanceof ServerPlayer p ? p : null;
        String sender = from.isEmpty() ? "?" : from;
        switch (prank) {
            case COAL -> {
                serverLevel.playSound(null, worldPosition, SoundEvents.VILLAGER_NO, SoundSource.BLOCKS, 1.0f, 1.0f);
                serverLevel.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5f, 1.4f);
            }
            case SNOWBALL -> {
                serverLevel.playSound(null, worldPosition, SoundEvents.SNOW_GOLEM_SHOOT, SoundSource.BLOCKS, 1.0f, 0.8f);
                serverLevel.playSound(null, worldPosition, SoundEvents.POWDER_SNOW_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
                double top = worldPosition.getY() + style().shape().height / 16.0 + 0.2;
                serverLevel.sendParticles(ParticleTypes.SNOWFLAKE, worldPosition.getX() + 0.5, top,
                        worldPosition.getZ() + 0.5, 40, 0.25, 0.3, 0.25, 0.08);
                if (player != null && near(player)) {
                    serverLevel.sendParticles(ParticleTypes.ITEM_SNOWBALL, player.getX(), player.getEyeY(), player.getZ(),
                            30, 0.3, 0.3, 0.3, 0.1);
                    // Just below fully frozen: the frost covers the screen and melts away, no damage.
                    player.setTicksFrozen(Math.max(player.getTicksFrozen(), FROST_TICKS));
                    serverLevel.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE,
                            SoundSource.PLAYERS, 0.6f, 1.2f);
                }
            }
            case JACK_IN_THE_BOX -> {
                serverLevel.playSound(null, worldPosition, SoundEvents.SLIME_JUMP, SoundSource.BLOCKS, 1.0f, 0.7f);
                serverLevel.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 0.8f, 1.5f);
                serverLevel.playSound(null, worldPosition, SoundEvents.WITCH_CELEBRATE, SoundSource.BLOCKS, 1.0f, 1.3f);
                if (player != null && near(player)) {
                    startle(player);
                }
            }
            default -> {
            }
        }
        if (player != null) {
            player.sendOverlayMessage(Component.translatable("christmaspresents.naughty." + prank.id() + ".message", sender)
                    .withStyle(ChatFormatting.RED));
        }
    }

    /** Frozen ticks for the snowball prank: vanilla only hurts from 140, the frost shows well before. */
    static final int FROST_TICKS = 130;

    private boolean near(ServerPlayer player) {
        return player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) < 36;
    }

    /** The jack-in-the-box makes the opener jump back a little. */
    private void startle(ServerPlayer player) {
        double dx = player.getX() - (worldPosition.getX() + 0.5);
        double dz = player.getZ() - (worldPosition.getZ() + 0.5);
        double length = Math.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4) {
            dx = -player.getLookAngle().x;
            dz = -player.getLookAngle().z;
            length = Math.max(1.0E-4, Math.sqrt(dx * dx + dz * dz));
        }
        player.setDeltaMovement(dx / length * 0.35, 0.3, dz / length * 0.35);
        player.connection.send(new ClientboundSetEntityMotionPacket(player));
    }

    /** The naughty list's lump of coal, signed by whoever wrapped it. */
    private ItemStack naughtyCoal() {
        ItemStack coal = new ItemStack(Items.COAL);
        coal.set(DataComponents.ITEM_NAME, Component.translatable("christmaspresents.naughty.coal.item"));
        if (!from.isEmpty()) {
            coal.set(DataComponents.LORE, new ItemLore(List.of(Component.translatable("christmaspresents.tooltip.from", from)
                    .withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)))));
        }
        return coal;
    }

    private void finishOpening(ServerLevel serverLevel) {
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 0.85;
        double z = worldPosition.getZ() + 0.5;
        List<ItemStack> gifts = new ArrayList<>();
        if (playedNaughty() == Naughty.COAL) {
            gifts.add(naughtyCoal());
        }
        for (int i = 0; i < SIZE; i++) {
            if (!items.get(i).isEmpty()) {
                gifts.add(items.get(i));
                items.set(i, ItemStack.EMPTY);
            }
        }
        for (int i = 0; i < gifts.size(); i++) {
            double angle = gifts.size() == 1 ? 0 : i * Math.PI * 2 / gifts.size();
            double spread = gifts.size() == 1 ? 0 : 0.18;
            ItemEntity entity = new ItemEntity(serverLevel, x + Math.cos(angle) * spread, y,
                    z + Math.sin(angle) * spread, gifts.get(i), Math.cos(angle) * 0.04, 0.22, Math.sin(angle) * 0.04);
            entity.setDefaultPickUpDelay();
            serverLevel.addFreshEntity(entity);
        }
        serverLevel.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.5f, 1.6f);
        openStart = -1;
        opener = null;
        serverLevel.removeBlock(worldPosition, false);
        ChristmasPresentsStats.opened();
    }

    private void sync() {
        setChanged();
        if (level != null) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, 3);
        }
    }

    // ---- saving

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items.clear();
        ContainerHelper.loadAllItems(input, items);
        style = new PresentStyle(input.getIntOr("Paper", PresentStyle.DEFAULT.paper()),
                input.getIntOr("Ribbon", PresentStyle.DEFAULT.ribbon()),
                PresentStyle.Pattern.of(input.getStringOr("Pattern", "plain")),
                PresentStyle.Shape.CUBE,
                PresentStyle.Bow.of(input.getStringOr("Bow", "bow")));
        to = input.getStringOr("To", "");
        from = input.getStringOr("From", "");
        wrapped = input.getBooleanOr("Wrapped", false);
        lock = Calendar.Lock.of(input.getStringOr("Lock", ""));
        naughty = Naughty.of(input.getStringOr("Naughty", ""));
        opensOn = input.getLongOr("OpensOn", -1L);
        openStart = input.getLongOr("OpenStart", -1L);
        opener = input.read("Opener", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, false);
        saveLook(output);
        output.putString("Naughty", naughty.id());
    }

    private void saveLook(ValueOutput output) {
        output.putInt("Paper", style.paper());
        output.putInt("Ribbon", style.ribbon());
        output.putString("Pattern", style.pattern().id());
        output.putString("Bow", style.bow().id());
        output.putString("To", to);
        output.putString("From", from);
        output.putBoolean("Wrapped", wrapped);
        output.putString("Lock", lock.id());
        output.putLong("OpensOn", opensOn);
        output.putLong("OpenStart", openStart);
        if (opener != null) {
            output.store("Opener", UUIDUtil.CODEC, opener);
        }
    }

    /** Block event 1: someone tried to open it who may not (yet); the present wobbles. */
    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == 1) {
            wobbleStart = level == null ? 0 : level.getGameTime();
            return true;
        }
        return super.triggerEvent(id, param);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Clients get the look always, but the gifts only once opening starts, so nobody can peek. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveLook(output);
        if (openStart >= 0) {
            ContainerHelper.saveAllItems(output, items, true);
        }
        // The prank stays a secret: the wrapper's menu needs it, the opener only sees it happen.
        if (!wrapped || openStart >= 0) {
            output.putString("Naughty", playedNaughty().id());
        }
        return output.buildResult();
    }

    // ---- item components: a picked-up present keeps everything

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        ItemContainerContents contents = components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        items.clear();
        contents.copyInto(items);
        CustomModelData model = components.get(DataComponents.CUSTOM_MODEL_DATA);
        if (model != null) {
            style = PresentItems.styleOf(model);
        }
        CustomData data = components.get(DataComponents.CUSTOM_DATA);
        if (data != null) {
            CompoundTag tag = data.copyTag();
            to = tag.getStringOr("To", "");
            from = tag.getStringOr("From", "");
            wrapped = tag.getBooleanOr("Wrapped", false);
            lock = Calendar.Lock.of(tag.getStringOr("Lock", ""));
            naughty = Naughty.of(tag.getStringOr("Naughty", ""));
            opensOn = tag.getLongOr("OpensOn", -1L);
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        components.set(DataComponents.CUSTOM_MODEL_DATA, PresentItems.modelData(style()));
        CompoundTag tag = new CompoundTag();
        tag.putString("To", to);
        tag.putString("From", from);
        tag.putBoolean("Wrapped", wrapped);
        tag.putString("Lock", lock.id());
        tag.putString("Naughty", naughty.id());
        tag.putLong("OpensOn", opensOn);
        components.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        ItemLore lore = PresentItems.lore(to, from, wrapped, lock);
        if (!lore.lines().isEmpty()) {
            components.set(DataComponents.LORE, lore);
        }
        if (!to.isEmpty()) {
            components.set(DataComponents.ITEM_NAME, Component.translatable("item.christmaspresents.present.for", to));
        }
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        super.removeComponentsFromTag(output);
        for (String key : new String[] {"Items", "Paper", "Ribbon", "Pattern", "Bow", "To", "From", "Wrapped", "Lock", "Naughty", "OpensOn", "OpenStart", "Opener"}) {
            output.discard(key);
        }
    }

    // ---- Container (the wrapping menu's five slots)

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    public boolean isEmpty() {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack result = ContainerHelper.removeItem(items, slot, count);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        stack.limitSize(getMaxStackSize(stack));
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return !wrapped && Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
    }
}

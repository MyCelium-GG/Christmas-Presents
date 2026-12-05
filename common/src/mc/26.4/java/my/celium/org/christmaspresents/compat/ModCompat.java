package my.celium.org.christmaspresents.compat;

import java.util.Optional;
import java.util.SequencedSet;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Calls that differ between Minecraft lines (this copy: 26.4, block sounds come in sets). */
public final class ModCompat {
    private ModCompat() {
    }

    public static SoundEvent woolPlace() {
        return sound(SoundEvents.WOOL.placeSound());
    }

    public static SoundEvent woolBreak() {
        return sound(SoundEvents.WOOL.breakSound());
    }

    public static SoundEvent powderSnowBreak() {
        return sound(SoundEvents.POWDER_SNOW.breakSound());
    }

    private static SoundEvent sound(Optional<Holder<SoundEvent>> sound) {
        return sound.map(Holder::value).orElse(SoundEvents.UI_BUTTON_CLICK.value());
    }

    /** Snowball bits flying apart. */
    public static ParticleOptions snowballBits() {
        return new ItemParticleOption(ParticleTypes.ITEM, Items.SNOWBALL);
    }

    /** Wool block sounds. */
    public static BlockBehaviour.Properties woolSounds(BlockBehaviour.Properties properties) {
        return properties.sound(BlockSoundSets.WOOL);
    }

    /** A tooltip display that hides the given components. */
    public static TooltipDisplay hiding(SequencedSet<DataComponentType<?>> hidden) {
        return new TooltipDisplay(TooltipDisplay.DEFAULT.splitLines(), false, hidden);
    }
}

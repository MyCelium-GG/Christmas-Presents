package my.celium.org.christmaspresents.compat;

import java.util.SequencedSet;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Calls that differ between Minecraft lines (this copy: 26.1 to 26.3). */
public final class ModCompat {
    private ModCompat() {
    }

    public static SoundEvent woolPlace() {
        return SoundEvents.WOOL_PLACE;
    }

    public static SoundEvent woolBreak() {
        return SoundEvents.WOOL_BREAK;
    }

    public static SoundEvent powderSnowBreak() {
        return SoundEvents.POWDER_SNOW_BREAK;
    }

    /** Snowball bits flying apart. */
    public static ParticleOptions snowballBits() {
        return ParticleTypes.ITEM_SNOWBALL;
    }

    /** Wool block sounds. */
    public static BlockBehaviour.Properties woolSounds(BlockBehaviour.Properties properties) {
        return properties.sound(SoundType.WOOL);
    }

    /** A tooltip display that hides the given components. */
    public static TooltipDisplay hiding(SequencedSet<DataComponentType<?>> hidden) {
        return new TooltipDisplay(false, hidden);
    }
}

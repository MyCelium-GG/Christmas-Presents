package my.celium.org.christmaspresents.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;

/** A block entity whose update tag hook has the same shape on every Minecraft line (this copy: 26.4). */
public abstract class CompatBlockEntity extends BlockEntity {
    protected CompatBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public final CompoundTag getUpdateTag(HolderGetter.Provider registries) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        writeUpdateTag(output);
        return output.buildResult();
    }

    /** Writes what clients get when the chunk loads or the block entity updates. */
    protected abstract void writeUpdateTag(TagValueOutput output);
}

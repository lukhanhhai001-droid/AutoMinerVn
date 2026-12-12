package vn.automine.autominevn.mixin;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vn.automine.autominevn.AutoMineVNClient;

/**
 * Detects server/client world updates that turn an air cell into a solid block.
 * This lets AutoMineVN react to newly placed blocks without polling the whole
 * selected cuboid every tick.
 */
@Mixin(ClientWorld.class)
public abstract class ClientWorldBlockUpdateMixin {
    private static final ThreadLocal<Map<BlockPos, Integer>> AUTOMINEVN_PENDING_AIR =
        ThreadLocal.withInitial(HashMap::new);

    @Shadow
    public abstract BlockState getBlockState(BlockPos pos);

    @Inject(
        method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z",
        at = @At("HEAD")
    )
    private void autominevn$beforeBlockUpdate(
            BlockPos pos, BlockState state, int flags, int maxUpdateDepth,
            CallbackInfoReturnable<Boolean> cir) {
        if (pos == null || !getBlockState(pos).isAir()) return;
        AUTOMINEVN_PENDING_AIR.get().merge(pos.toImmutable(), 1, Integer::sum);
    }

    @Inject(
        method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z",
        at = @At("TAIL")
    )
    private void autominevn$afterBlockUpdate(
            BlockPos pos, BlockState state, int flags, int maxUpdateDepth,
            CallbackInfoReturnable<Boolean> cir) {
        if (pos == null) return;
        Map<BlockPos, Integer> pending = AUTOMINEVN_PENDING_AIR.get();
        BlockPos key = pos.toImmutable();
        Integer depth = pending.get(key);
        if (depth == null) return;
        if (depth > 1) {
            pending.put(key, depth - 1);
            return;
        }
        pending.remove(key);
        if (pending.isEmpty()) AUTOMINEVN_PENDING_AIR.remove();
        if (cir.getReturnValueZ() && !getBlockState(pos).isAir()) {
            AutoMineVNClient.onBlockAppeared(pos);
        }
    }
}

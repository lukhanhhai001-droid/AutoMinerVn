package vn.automine.autominevn.mixin;

import java.util.ArrayDeque;

import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import vn.automine.autominevn.AutoMineVNClient;

/**
 * Detects both block placement and block removal in the client world. A per-call
 * stack keeps nested block updates at the same position from consuming the
 * outer update's pending state.
 */
@Mixin(ClientWorld.class)
public abstract class ClientWorldBlockUpdateMixin {
    private record PendingUpdate(BlockPos pos, boolean wasAir) {}

    private static final ThreadLocal<ArrayDeque<PendingUpdate>> AUTOMINEVN_UPDATES =
        ThreadLocal.withInitial(ArrayDeque::new);

    @Inject(
        method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z",
        at = @At("HEAD")
    )
    private void autominevn$beforeBlockUpdate(
            BlockPos pos, BlockState state, int flags, int maxUpdateDepth,
            CallbackInfoReturnable<Boolean> cir) {
        if (pos == null) return;
        boolean wasAir = ((ClientWorld)(Object)this).getBlockState(pos).isAir();
        AUTOMINEVN_UPDATES.get().addLast(new PendingUpdate(pos.toImmutable(), wasAir));
    }

    @Inject(
        method = "setBlockState(Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;II)Z",
        at = @At("TAIL")
    )
    private void autominevn$afterBlockUpdate(
            BlockPos pos, BlockState state, int flags, int maxUpdateDepth,
            CallbackInfoReturnable<Boolean> cir) {
        if (pos == null) return;
        ArrayDeque<PendingUpdate> updates = AUTOMINEVN_UPDATES.get();
        PendingUpdate update = updates.pollLast();
        if (updates.isEmpty()) AUTOMINEVN_UPDATES.remove();
        if (update == null || !update.pos().equals(pos) || !cir.getReturnValueZ()) return;
        boolean isAir = ((ClientWorld)(Object)this).getBlockState(pos).isAir();
        if (update.wasAir() && !isAir) {
            AutoMineVNClient.onBlockAppeared(pos);
        } else if (!update.wasAir() && isAir) {
            AutoMineVNClient.onBlockRemoved(pos);
        }
    }
}

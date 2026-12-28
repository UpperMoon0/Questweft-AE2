package dev.nstut.questweft.ae2.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.crafting.CraftingLink;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.nstut.questweft.api.Processing;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = CraftingCpuLogic.class, remap = false)
abstract class CpuJobCompletion {
    @Shadow @Final private CraftingCPUCluster cluster;

    // The unsuccessful branch cancels the link instead. Never watch individual grid inserts.
    @Redirect(method = "finishJob(Z)V", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lappeng/crafting/CraftingLink;markDone()V"))
    private void questweft$completed(CraftingLink link) {
        var result = cluster.craftingLogic.getFinalJobOutput();
        boolean eligible = !link.isCanceled() && !link.isDone() && result != null && result.amount() > 0;
        link.markDone();
        if (eligible && !link.isCanceled() && result.what() instanceof AEItemKey item
                && cluster.getSrc() != null && cluster.getSrc().machine().orElse(null) instanceof BlockEntity source) {
            Processing.record(source, "questweft_ae2:completed_job", link, null, ItemStack.EMPTY, item.toStack());
        }
    }
}

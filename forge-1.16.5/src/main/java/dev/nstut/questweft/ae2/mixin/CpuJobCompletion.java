package dev.nstut.questweft.ae2.mixin;

import appeng.api.storage.data.IAEItemStack;
import appeng.crafting.CraftingLink;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.nstut.questweft.ae2.CpuCredit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = CraftingCPUCluster.class, remap = false)
abstract class CpuJobCompletion {
    @Shadow private boolean isComplete;
    @Shadow private IAEItemStack finalOutput;

    @Redirect(method = "completeJob()V", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lappeng/crafting/CraftingLink;markDone()V"))
    private void questweft$completed(CraftingLink link) {
        CpuCredit.commit(link, (CraftingCPUCluster) (Object) this, finalOutput, isComplete);
    }
}

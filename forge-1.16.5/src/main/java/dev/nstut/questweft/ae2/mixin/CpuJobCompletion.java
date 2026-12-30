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

    @Redirect(method = "injectItems", require = 4, allow = 4, at = @At(value = "INVOKE",
            target = "Lappeng/crafting/CraftingLink;injectItems(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/config/Actionable;)Lappeng/api/storage/data/IAEItemStack;"))
    private IAEItemStack questweft$accepted(CraftingLink link, IAEItemStack offered, appeng.api.config.Actionable mode) {
        // AE2 decrements finalOutput before delivery. Only the terminal delivery and
        // completeJob share an eligibility snapshot. Earlier deliveries are independent.
        return CpuCredit.accept(link, (CraftingCPUCluster)(Object)this, offered, mode,
                finalOutput != null && finalOutput.getStackSize() <= 0 ? link : new Object());
    }

    @Redirect(method = "completeJob()V", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lappeng/crafting/CraftingLink;markDone()V"))
    private void questweft$completed(CraftingLink link) {
        CpuCredit.commit(link, (CraftingCPUCluster) (Object) this, finalOutput, isComplete);
    }
}

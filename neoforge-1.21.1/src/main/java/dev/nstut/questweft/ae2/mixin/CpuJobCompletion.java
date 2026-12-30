package dev.nstut.questweft.ae2.mixin;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.config.Actionable;
import net.minecraft.core.registries.BuiltInRegistries;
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

    @org.spongepowered.asm.mixin.Unique private Object questweft$insertToken;

    // A terminal insert can both deliver resources and finish a job. Keep one identity
    // for both reports, even with multiple partial inserts or nested callbacks in a tick.
    @com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod(method = "insert")
    private long questweft$scope(AEKey key, long amount, Actionable mode,
            com.llamalad7.mixinextras.injector.wrapoperation.Operation<Long> original) {
        Object prior = questweft$insertToken;
        questweft$insertToken = mode == Actionable.MODULATE ? new Object() : null;
        try {
            return original.call(key, amount, mode);
        } finally {
            questweft$insertToken = prior;
        }
    }

    // One call per offered final stack. Record only the quantity committed by the requester.
    @Redirect(method = "insert", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/crafting/CraftingLink;insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;)J"))
    private long questweft$delivered(CraftingLink link, AEKey key, long amount, Actionable action) {
        long accepted = link.insert(key, amount, action);
        if (action == Actionable.MODULATE && accepted > 0 && accepted <= amount && cluster.getSrc() != null
                && cluster.getSrc().machine().orElse(null) instanceof BlockEntity source) {
            if (key instanceof AEItemKey item)
                Processing.recordQuantity(source, "questweft_ae2:delivered_item", questweft$insertToken, item.toStack(), accepted);
            else if (key instanceof AEFluidKey fluid)
                Processing.recordFluid(source, "questweft_ae2:delivered_fluid", questweft$insertToken,
                        BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString(), accepted);
        }
        return accepted;
    }

    // The unsuccessful branch cancels the link instead. Never watch individual grid inserts.
    @Redirect(method = "finishJob(Z)V", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lappeng/crafting/CraftingLink;markDone()V"))
    private void questweft$completed(CraftingLink link) {
        var result = cluster.craftingLogic.getFinalJobOutput();
        boolean eligible = !link.isCanceled() && !link.isDone() && result != null && result.amount() > 0;
        Object operation = questweft$insertToken != null ? questweft$insertToken : link;
        link.markDone();
        if (eligible && !link.isCanceled()
                && cluster.getSrc() != null && cluster.getSrc().machine().orElse(null) instanceof BlockEntity source) {
            if (result.what() instanceof AEFluidKey fluid)
                Processing.recordFluid(source, "questweft_ae2:completed_fluid_job", operation,
                        BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString(), 1);
            else if (result.what() instanceof AEItemKey item)
                Processing.record(source, "questweft_ae2:completed_job", operation, null, ItemStack.EMPTY, item.toStack());
        }
    }
}

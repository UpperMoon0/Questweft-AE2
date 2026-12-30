package dev.nstut.questweft.ae2.mixin;

import appeng.crafting.execution.ExecutingCraftingJob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ExecutingCraftingJob.class, remap = false)
public interface JobAmount {
    @Accessor("remainingAmount")
    long questweft$remaining();
}

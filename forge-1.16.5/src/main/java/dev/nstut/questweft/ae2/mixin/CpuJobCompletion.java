package dev.nstut.questweft.ae2.mixin;

import appeng.api.storage.data.IAEItemStack;
import appeng.crafting.CraftingLink;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.nstut.questweft.ae2.CpuCredit;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = CraftingCPUCluster.class, remap = false)
abstract class CpuJobCompletion {
    @Shadow private boolean isComplete;
    @Shadow private IAEItemStack finalOutput;
    @Shadow @Final private java.util.Map<ICraftingPatternDetails, ?> tasks;
    @Unique private ResourceLocation questweft$pattern;

    // Capture only a unique root producer while all submitted tasks are still present.
    // Inputs can later be fulfilled manually, so the key never proves manufacture.
    @Inject(method = "submitJob", at = @At("RETURN"), require = 6, allow = 6)
    private void questweft$submitted(CallbackInfoReturnable<ICraftingLink> result) {
        if (result.getReturnValue() == null) return; // A rejected submission cannot replace an active key.
        questweft$pattern = null;
        if (finalOutput == null) return;
        ICraftingPatternDetails root = null;
        try {
            for (ICraftingPatternDetails details : tasks.keySet()) {
                for (IAEItemStack output : details.getOutputs()) {
                    if (output == null || !output.isSameType(finalOutput)) continue;
                    if (root != null) return;
                    root = details;
                    break;
                }
            }
            if (root instanceof appeng.helpers.CraftingPatternDetails && !root.isCraftable())
                questweft$pattern = dev.nstut.questweft.ae2.PatternKey.of(root.getPattern());
        } catch (RuntimeException unavailable) {
            // A third-party pattern may not expose its outputs. Keep the job unfiltered.
            questweft$pattern = null;
        }
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"), require = 1)
    private void questweft$store(CompoundNBT tag, CallbackInfo info) {
        if (questweft$pattern != null && !isComplete && finalOutput != null && finalOutput.getStackSize() > 0)
            tag.putString("questweft:processing_pattern", questweft$pattern.toString());
        else tag.remove("questweft:processing_pattern");
    }

    @Inject(method = "readFromNBT", at = @At("RETURN"), require = 1)
    private void questweft$restore(CompoundNBT tag, CallbackInfo info) {
        String key = tag.getString("questweft:processing_pattern");
        questweft$pattern = key.startsWith("questweft_ae2:pattern/") ? ResourceLocation.tryParse(key) : null;
    }

    @Redirect(method = "injectItems", require = 4, allow = 4, at = @At(value = "INVOKE",
            target = "Lappeng/crafting/CraftingLink;injectItems(Lappeng/api/storage/data/IAEItemStack;Lappeng/api/config/Actionable;)Lappeng/api/storage/data/IAEItemStack;"))
    private IAEItemStack questweft$accepted(CraftingLink link, IAEItemStack offered, appeng.api.config.Actionable mode) {
        // AE2 decrements finalOutput before delivery. Only the terminal delivery and
        // completeJob share an eligibility snapshot. Earlier deliveries are independent.
        return CpuCredit.accept(link, (CraftingCPUCluster)(Object)this, offered, mode,
                finalOutput != null && finalOutput.getStackSize() <= 0 ? link : new Object(), questweft$pattern);
    }

    @Redirect(method = "completeJob()V", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lappeng/crafting/CraftingLink;markDone()V"))
    private void questweft$completed(CraftingLink link) {
        CpuCredit.commit(link, (CraftingCPUCluster) (Object) this, finalOutput, isComplete, questweft$pattern);
    }
}

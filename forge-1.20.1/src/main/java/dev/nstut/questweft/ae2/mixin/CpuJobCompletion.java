package dev.nstut.questweft.ae2.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.*;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.crafting.CraftingLink;
import appeng.crafting.execution.CraftingCpuLogic;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.nstut.questweft.api.Processing;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CraftingCpuLogic.class, remap = false)
abstract class CpuJobCompletion {
    @Shadow @Final private CraftingCPUCluster cluster;
    @Unique private ResourceLocation questweft$pattern;
    @Shadow private appeng.crafting.execution.ExecutingCraftingJob job;

    // This identifies the submitted processing layout, never the machine which made the output.
    @Inject(method = "trySubmitJob", at = @At("RETURN"))
    private void questweft$plan(IGrid grid, ICraftingPlan plan, IActionSource src, ICraftingRequester requester,
                                 CallbackInfoReturnable<ICraftingSubmitResult> result) {
        if (!result.getReturnValue().successful()) return;
        questweft$pattern = null;
        var roots = plan.patternTimes().keySet().stream()
                .filter(p -> p.getPrimaryOutput().what().equals(plan.finalOutput().what())).toList();
        if (roots.size() == 1 && roots.get(0) instanceof appeng.crafting.pattern.AEProcessingPattern pattern) {
            var tag = pattern.getDefinition().toStack().getTag();
            if (tag == null) return;
            var id = java.util.UUID.nameUUIDFromBytes(tag.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            questweft$pattern = ResourceLocation.fromNamespaceAndPath("questweft_ae2", "pattern/" + id);
        }
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"))
    private void questweft$save(CompoundTag tag, CallbackInfo info) {
        if (questweft$pattern != null && cluster.craftingLogic.hasJob())
            tag.putString("questweft:processing_pattern", questweft$pattern.toString());
        else tag.remove("questweft:processing_pattern");
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"))
    private void questweft$restore(CompoundTag tag, CallbackInfo info) {
        questweft$pattern = tag.contains("questweft:processing_pattern")
                ? ResourceLocation.tryParse(tag.getString("questweft:processing_pattern")) : null;
    }

    @Redirect(method = "executeCrafting", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingProvider;pushPattern(Lappeng/api/crafting/IPatternDetails;[Lappeng/api/stacks/KeyCounter;)Z"))
    private boolean questweft$dispatch(ICraftingProvider provider, appeng.api.crafting.IPatternDetails plan,
                                      appeng.api.stacks.KeyCounter[] inputs) {
        return dev.nstut.questweft.ae2.Dispatch.push(cluster, cluster.craftingLogic.getLastLink(),
                provider, plan, inputs);
    }

    // CraftingLink.insert returns the requester's actual accepted amount, or zero for no requester.
    @Redirect(method = "insert", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/crafting/CraftingLink;insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;)J"))
    private long questweft$delivery(CraftingLink link, AEKey key, long offered, Actionable mode) {
        // AE2 decrements remainingAmount by the offer, even if only part is accepted.
        // A terminal offer shares markDone's token. Separate same-tick partials must not.
        boolean terminal = job != null && offered >= ((JobAmount)job).questweft$remaining();
        long accepted = link.insert(key, offered, mode);
        if (mode == Actionable.MODULATE && accepted > 0 && accepted <= offered
                && cluster.getSrc() != null && cluster.getSrc().machine().orElse(null) instanceof BlockEntity source) {
            Object token = terminal ? link : new Object();
            if (key instanceof AEItemKey item && accepted <= Integer.MAX_VALUE) {
                Processing.recordUnits(source, "questweft_ae2:delivered_items", token, questweft$pattern,
                        ItemStack.EMPTY, item.toStack((int) accepted));
            } else if (key instanceof AEFluidKey fluid) {
                Processing.recordFluid(source, "questweft_ae2:delivered_fluid", token, questweft$pattern,
                        BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString(), accepted);
            }
        }
        return accepted;
    }

    // The unsuccessful branch cancels the link instead. Never watch individual grid inserts.
    @Redirect(method = "finishJob(Z)V", require = 1, allow = 1,
            at = @At(value = "INVOKE", target = "Lappeng/crafting/CraftingLink;markDone()V"))
    private void questweft$completed(CraftingLink link) {
        var result = cluster.craftingLogic.getFinalJobOutput();
        boolean eligible = !link.isCanceled() && !link.isDone() && result != null && result.amount() > 0;
        link.markDone();
        if (eligible && !link.isCanceled() && cluster.getSrc() != null
                && cluster.getSrc().machine().orElse(null) instanceof BlockEntity source) {
            if (result.what() instanceof AEItemKey item) {
                Processing.record(source, "questweft_ae2:completed_job", link, questweft$pattern, ItemStack.EMPTY, item.toStack());
            } else if (result.what() instanceof AEFluidKey fluid) {
                Processing.recordFluid(source, "questweft_ae2:fluid_jobs", link, questweft$pattern,
                        BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString(), 1L);
                Processing.recordFluid(source, "questweft_ae2:completed_fluid", link, questweft$pattern,
                        BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString(), result.amount());
            }
        }
    }
}

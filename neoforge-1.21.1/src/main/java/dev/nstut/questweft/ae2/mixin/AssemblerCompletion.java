package dev.nstut.questweft.ae2.mixin;

import appeng.api.ids.AEComponents;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import appeng.crafting.pattern.AECraftingPattern;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.nstut.questweft.api.Processing;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MolecularAssemblerBlockEntity.class, remap = false)
abstract class AssemblerCompletion {
    @Shadow private boolean forcePlan;
    @Shadow private IMolecularAssemblerSupportedPattern myPlan;

    // AE2 can discard the plan during pushOut. Keep the recipe and first occupied input for this invocation only.
    @Inject(method = "tickingRequest", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/crafting/CraftingEvent;fireAutoCraftingEvent(Lnet/minecraft/world/level/Level;Lappeng/api/crafting/IPatternDetails;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/Container;)V"))
    private void questweft$capture(CallbackInfoReturnable<TickRateModulation> callback,
                                   @Local CraftingInput input,
                                   @Share("recipe") LocalRef<ResourceLocation> recipe,
                                   @Share("first") LocalRef<ItemStack> first,
                                    @Share("pushed") com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef pushed) {
        pushed.set(forcePlan);
        if (!(myPlan instanceof AECraftingPattern pattern)) return;
        var encoded = pattern.getDefinition().get(AEComponents.ENCODED_CRAFTING_PATTERN);
        if (encoded == null) return;
        for (int i = 0; i < input.size(); i++) {
            if (!input.getItem(i).isEmpty()) {
                first.set(input.getItem(i).copy());
                recipe.set(encoded.recipeId());
                break;
            }
        }
    }

    // Only the successful craft branch reaches this conversion, after all remainder slots are committed.
    @Inject(method = "tickingRequest", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/api/stacks/AEItemKey;of(Lnet/minecraft/world/item/ItemStack;)Lappeng/api/stacks/AEItemKey;"))
    private void questweft$complete(CallbackInfoReturnable<TickRateModulation> callback,
                                    @Local ItemStack output,
                                    @Share("recipe") LocalRef<ResourceLocation> recipe,
                                    @Share("first") LocalRef<ItemStack> first,
                                    @Share("pushed") com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef pushed) {
        if (recipe.get() != null && !output.isEmpty()) {
            Object operation = new Object();
            Processing.record((MolecularAssemblerBlockEntity) (Object) this, "questweft_ae2:assembly",
                    operation, recipe.get(), first.get(), output);
            if (pushed.get()) {
                Processing.record((MolecularAssemblerBlockEntity) (Object) this, "questweft_ae2:requested_assembly",
                        operation, recipe.get(), first.get(), output);
            }
        }
    }
}

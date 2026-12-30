package dev.nstut.questweft.ae2.mixin;

import appeng.api.networking.ticking.TickRateModulation;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import dev.nstut.questweft.ProcessingTask;
import dev.nstut.questweft.api.Processing;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MolecularAssemblerBlockEntity.class, remap = false)
abstract class AssemblerCompletion {
    @Shadow private boolean forcePlan;
    @Shadow private IMolecularAssemblerSupportedPattern myPlan;
    @Shadow @Final private CraftingContainer craftingInv;
    @Unique private ResourceLocation questweft$recipe;
    @Unique private ItemStack questweft$first;
    @Unique private boolean questweft$pushed;

    @Unique private dev.nstut.questweft.ae2.Dispatch questweft$pending;
    @Unique private appeng.blockentity.crafting.CraftingBlockEntity questweft$cpu;

    @Inject(method = "pushPattern", at = @At("RETURN"), require = 2, allow = 2)
    private void questweft$accept(CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) questweft$pending = dev.nstut.questweft.ae2.Dispatch.claim(myPlan);
    }

    // The plan and input slots may be cleared during pushOut. Capture only a successful craft.
    @Inject(method = "tickingRequest", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/crafting/CraftingEvent;fireAutoCraftingEvent(Lnet/minecraft/world/level/Level;Lappeng/api/crafting/IPatternDetails;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/Container;)V"))
    private void questweft$capture(CallbackInfoReturnable<TickRateModulation> callback) {
        questweft$pushed = forcePlan;
        questweft$cpu = forcePlan && questweft$pending != null ? questweft$pending.source(myPlan) : null;
        questweft$pending = null;
        questweft$recipe = null;
        questweft$first = null;
        if (!(myPlan instanceof RecipeAccess access)) return;
        for (int i = 0; i < craftingInv.getContainerSize(); i++) {
            var input = craftingInv.getItem(i);
            if (!input.isEmpty()) {
                questweft$first = input.copy();
                questweft$recipe = access.questweft$recipe().getId();
                return;
            }
        }
    }

    // This conversion follows the remainder loop. Observe the output without changing it.
    @ModifyArg(method = "tickingRequest", require = 1, allow = 1, index = 0, at = @At(value = "INVOKE",
            target = "Lappeng/api/stacks/AEItemKey;of(Lnet/minecraft/world/item/ItemStack;)Lappeng/api/stacks/AEItemKey;"))
    private ItemStack questweft$complete(ItemStack output) {
        var cpu = questweft$cpu;
        questweft$cpu = null;
        var recipe = questweft$recipe;
        var input = questweft$first;
        questweft$recipe = null;
        questweft$first = null;
        if (recipe != null && !output.isEmpty()) {
            Object operation = new Object();
            Processing.record((MolecularAssemblerBlockEntity) (Object) this, "questweft_ae2:assembly",
                    operation, recipe, input, output);
            Processing.recordUnits((MolecularAssemblerBlockEntity) (Object) this, "questweft_ae2:assembled_items",
                    operation, recipe, input, output);
            if (cpu != null) {
                // One team's gate must see one operation. Only two independently
                // linked owners can claim different roles on distinct receipts.
                var assemblerOwner = ProcessingTask.linkedOwner((MolecularAssemblerBlockEntity)(Object)this);
                var cpuOwner = ProcessingTask.linkedOwner(cpu);
                Object receipt = assemblerOwner != null && cpuOwner != null && !assemblerOwner.equals(cpuOwner)
                        ? new Object() : operation;
                Processing.record(cpu, "questweft_ae2:cpu_assembly", receipt, recipe, input, output);
            }
            if (questweft$pushed) {
                Processing.record((MolecularAssemblerBlockEntity) (Object) this, "questweft_ae2:requested_assembly",
                        operation, recipe, input, output);
            }
        }
        return output;
    }
}

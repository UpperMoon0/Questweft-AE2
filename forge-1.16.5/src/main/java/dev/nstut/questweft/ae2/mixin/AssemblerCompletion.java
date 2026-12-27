package dev.nstut.questweft.ae2.mixin;

import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.tile.crafting.MolecularAssemblerTileEntity;
import dev.nstut.questweft.api.Processing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = MolecularAssemblerTileEntity.class, remap = false)
abstract class AssemblerCompletion {
    @Shadow private boolean forcePlan;
    @Shadow private ICraftingPatternDetails myPlan;
    @Shadow @Final private CraftingInventory craftingInv;
    @Unique private ResourceLocation questweft$recipe;
    @Unique private ItemStack questweft$first;
    @Unique private boolean questweft$pushed;

    // The plan and input slots may be cleared during pushOut. Capture only a successful craft.
    @Inject(method = "tickingRequest", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fml/hooks/BasicEventHooks;firePlayerCraftingEvent(Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/inventory/IInventory;)V"))
    private void questweft$capture(CallbackInfoReturnable<TickRateModulation> callback) {
        questweft$pushed = forcePlan;
        questweft$recipe = null;
        questweft$first = null;
        if (myPlan == null || !myPlan.isCraftable()) return;
        ItemStack pattern = myPlan.getPattern();
        if (!(pattern.getItem() instanceof appeng.items.misc.EncodedPatternItem) || !pattern.hasTag()) return;
        for (int i = 0; i < craftingInv.getContainerSize(); i++) {
            ItemStack input = craftingInv.getItem(i);
            if (!input.isEmpty()) {
                questweft$first = input.copy();
                questweft$recipe = ((appeng.items.misc.EncodedPatternItem)pattern.getItem()).getCraftingRecipeId(pattern);
                return;
            }
        }
    }

    // This conversion follows the remainder loop. Observe the output without changing it.
    @ModifyArg(method = "tickingRequest", require = 1, allow = 1, index = 0, at = @At(value = "INVOKE",
            target = "Lappeng/util/item/AEItemStack;fromItemStack(Lnet/minecraft/item/ItemStack;)Lappeng/util/item/AEItemStack;"))
    private ItemStack questweft$complete(ItemStack output) {
        ResourceLocation recipe = questweft$recipe;
        ItemStack input = questweft$first;
        questweft$recipe = null;
        questweft$first = null;
        if (recipe != null && !output.isEmpty()) {
            Object operation = new Object();
            Processing.record((MolecularAssemblerTileEntity) (Object) this, "questweft_ae2:assembly",
                    operation, recipe, input, output);
            if (questweft$pushed) {
                Processing.record((MolecularAssemblerTileEntity) (Object) this, "questweft_ae2:requested_assembly",
                        operation, recipe, input, output);
            }
        }
        return output;
    }
}

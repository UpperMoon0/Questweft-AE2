package dev.nstut.questweft.ae2.mixin;

import appeng.parts.AEBasePart;
import appeng.util.InventoryAdaptor;
import net.minecraft.item.ItemStack;
import dev.nstut.questweft.ae2.Traffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import appeng.parts.automation.ExportBusPart;

@Mixin(value = ExportBusPart.class, remap = false)
abstract class ExportTraffic {
    @Redirect(method = "pushItemIntoTarget", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/util/InventoryAdaptor;addItems(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/item/ItemStack;"))
    private ItemStack questweft$deliver(InventoryAdaptor target, ItemStack stack) {
        return Traffic.deliver(target, stack, (AEBasePart)(Object)this);
    }
}

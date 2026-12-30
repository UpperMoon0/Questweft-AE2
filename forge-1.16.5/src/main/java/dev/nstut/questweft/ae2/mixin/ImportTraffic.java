package dev.nstut.questweft.ae2.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.IActionSource;
import appeng.api.storage.IMEInventory;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEStack;
import appeng.parts.AEBasePart;
import net.minecraft.item.ItemStack;
import dev.nstut.questweft.ae2.Traffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import appeng.parts.automation.ImportBusPart;

@Mixin(value = ImportBusPart.class, remap = false)
abstract class ImportTraffic {
    @Redirect(method = "importStuff", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/util/Platform;poweredInsert(Lappeng/api/networking/energy/IEnergySource;Lappeng/api/storage/IMEInventory;Lappeng/api/storage/data/IAEStack;Lappeng/api/networking/security/IActionSource;)Lappeng/api/storage/data/IAEStack;"))
    private IAEStack<?> questweft$powered(IEnergySource energy, IMEInventory<appeng.api.storage.data.IAEItemStack> inv,
                                          IAEStack<?> stack, IActionSource actor) {
        return Traffic.powered(energy, inv, stack, actor, (AEBasePart)(Object)this);
    }

    @Redirect(method = "importStuff", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lappeng/api/storage/IMEMonitor;injectItems(Lappeng/api/storage/data/IAEStack;Lappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)Lappeng/api/storage/data/IAEStack;"))
    private IAEStack<?> questweft$retry(IMEMonitor<appeng.api.storage.data.IAEItemStack> inv, IAEStack<?> stack,
                                        Actionable mode, IActionSource actor) {
        return Traffic.retry(inv, stack, mode, actor, (AEBasePart)(Object)this);
    }
}

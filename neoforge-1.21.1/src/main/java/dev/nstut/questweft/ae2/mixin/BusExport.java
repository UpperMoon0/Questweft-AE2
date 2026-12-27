package dev.nstut.questweft.ae2.mixin;

import appeng.api.behaviors.StackTransferContext;
import appeng.api.stacks.AEKey;
import appeng.parts.automation.ExportBusPart;
import appeng.parts.automation.StorageExportStrategy;
import dev.nstut.questweft.ae2.BusTraffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = StorageExportStrategy.class, remap = false)
abstract class BusExport {
    @Inject(method = "transfer", require = 1, at = @At("RETURN"))
    private void questweft$accepted(StackTransferContext context, AEKey key, long requested, CallbackInfoReturnable<Long> result) {
        BusTraffic.record(context.getActionSource(), key, result.getReturnValueJ(), ExportBusPart.class);
    }
}

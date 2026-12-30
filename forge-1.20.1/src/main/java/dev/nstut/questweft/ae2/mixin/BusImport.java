package dev.nstut.questweft.ae2.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import appeng.parts.automation.ImportBusPart;
import appeng.parts.automation.StorageImportStrategy;
import dev.nstut.questweft.ae2.BusTraffic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = StorageImportStrategy.class, remap = false)
abstract class BusImport {
    // The first call simulates capacity. The second returns what the ME inventory accepted.
    @Redirect(method = "transfer", require = 1, allow = 1, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lappeng/api/storage/MEStorage;insert(Lappeng/api/stacks/AEKey;JLappeng/api/config/Actionable;Lappeng/api/networking/security/IActionSource;)J"))
    private long questweft$accepted(MEStorage storage, AEKey key, long amount, Actionable mode, IActionSource source) {
        long accepted = storage.insert(key, amount, mode, source);
        if (mode == Actionable.MODULATE) BusTraffic.record(source, key, accepted, ImportBusPart.class);
        return accepted;
    }
}

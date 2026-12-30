package dev.nstut.questweft.ae2.mixin;

import appeng.api.implementations.blockentities.IWirelessAccessPoint;
import appeng.helpers.WirelessTerminalMenuHost;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The ordinary host getter performs another range scan and changes the session. */
@Mixin(value = WirelessTerminalMenuHost.class, remap = false)
public interface WirelessSession {
    @Accessor("myWap")
    IWirelessAccessPoint questweft$accessPoint();
}

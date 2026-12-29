package dev.nstut.questweft.ae2.mixin;

import dev.nstut.questweft.ae2.Traffic;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = appeng.fluids.parts.FluidImportBusPart.class, remap = false)
abstract class FluidImport {
    @Redirect(method = "doBusWork", require = 1, allow = 1, at = @At(value = "INVOKE",
            target = "Lnet/minecraftforge/fluids/capability/IFluidHandler;drain(Lnet/minecraftforge/fluids/FluidStack;Lnet/minecraftforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/minecraftforge/fluids/FluidStack;"))
    private FluidStack questweft$move(IFluidHandler tank, FluidStack stack, IFluidHandler.FluidAction mode) {
        int offered = stack.getAmount();
        FluidStack result = tank.drain(stack, mode);
        if (mode.execute()) Traffic.fluid((appeng.parts.AEBasePart)(Object)this, offered, result.getAmount());
        return result;
    }
}

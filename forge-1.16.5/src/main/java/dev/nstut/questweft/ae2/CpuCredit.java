package dev.nstut.questweft.ae2;

import appeng.api.storage.data.IAEItemStack;
import appeng.crafting.CraftingLink;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.nstut.questweft.api.Processing;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.tileentity.TileEntity;

public final class CpuCredit {
    private CpuCredit() {}

    public static IAEItemStack accept(CraftingLink link, CraftingCPUCluster cluster, IAEItemStack offered,
                                      appeng.api.config.Actionable mode, Object operation, ResourceLocation pattern) {
        if (mode != appeng.api.config.Actionable.MODULATE || link.isCanceled() || link.isDone())
            return link.injectItems(offered, mode);
        long count = offered.getStackSize();
        ItemStack output = offered.getDefinition().copy();
        IAEItemStack returned = link.injectItems(offered, mode);
        long refused = returned == null ? 0 : returned.getStackSize();
        if (refused >= 0 && refused < count && !output.isEmpty() && cluster.getActionSource() != null) {
            Object source = cluster.getActionSource().machine().orElse(null);
            if (source instanceof TileEntity)
                dev.nstut.questweft.ProcessingTask.quantity((TileEntity) source,
                        new net.minecraft.util.ResourceLocation("questweft_ae2:accepted_output"),
                        operation, pattern, ItemStack.EMPTY, output, null, count - refused);
        }
        return returned;
    }

    // finalOutput is the remaining quantity, so use the shared item definition at zero.
    public static void commit(CraftingLink link, CraftingCPUCluster cluster, IAEItemStack output, boolean complete, ResourceLocation pattern) {
        boolean eligible = !complete && !link.isCanceled() && !link.isDone()
                && output != null && output.getStackSize() <= 0;
        link.markDone();
        if (!eligible || link.isCanceled() || cluster.getActionSource() == null) return;
        Object source = cluster.getActionSource().machine().orElse(null);
        ItemStack item = output.getDefinition();
        if (source instanceof TileEntity && item != null && !item.isEmpty())
            Processing.record((TileEntity) source, "questweft_ae2:completed_job", link, pattern, ItemStack.EMPTY, item.copy());
    }
}

package dev.nstut.questweft.ae2;

import appeng.api.storage.data.IAEItemStack;
import appeng.crafting.CraftingLink;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import dev.nstut.questweft.api.Processing;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;

public final class CpuCredit {
    private CpuCredit() {}

    // finalOutput is the remaining quantity, so use the shared item definition at zero.
    public static void commit(CraftingLink link, CraftingCPUCluster cluster, IAEItemStack output, boolean complete) {
        boolean eligible = !complete && !link.isCanceled() && !link.isDone()
                && output != null && output.getStackSize() <= 0;
        link.markDone();
        if (!eligible || link.isCanceled() || cluster.getActionSource() == null) return;
        Object source = cluster.getActionSource().machine().orElse(null);
        ItemStack item = output.getDefinition();
        if (source instanceof TileEntity && item != null && !item.isEmpty())
            Processing.record((TileEntity) source, "questweft_ae2:completed_job", link, null, ItemStack.EMPTY, item.copy());
    }
}

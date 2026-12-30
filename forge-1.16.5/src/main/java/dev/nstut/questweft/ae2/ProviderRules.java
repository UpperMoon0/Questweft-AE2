package dev.nstut.questweft.ae2;

import dev.nstut.questweft.api.EditorRules;
import appeng.core.Api;
import net.minecraft.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

final class ProviderRules {
    private ProviderRules() {}

    static void register() {
        EditorRules.flag("questweft_ae2:online");
        EditorRules.flag("questweft_ae2:controller");
        for (String metric : new String[]{"online", "controller", "channels", "local_channels", "devices",
                "cpu_count", "cpu_bytes", "coprocessors", "jobs", "power", "power_capacity", "consumption",
                "wireless", "imported_fluids", "exported_fluids", "p2p_channels", "channel_peak", "wireless_users", "external_targets", "importers", "exporters", "imported_items", "exported_items", "p2p"})
            EditorRules.noFilter("questweft_ae2:" + metric);
        for (String metric : new String[]{"item_stock", "patterns"})
            EditorRules.register("questweft_ae2:" + metric, EditorRules.Kind.ITEM, false, false,
                    "questweft.editor.item", id -> true);
        for (String metric : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"})
            EditorRules.register("questweft_ae2:" + metric, EditorRules.Kind.ITEM, true, false,
                    "questweft.editor.cell", id -> Api.instance().registries().cell()
                            .isCellHandled(new ItemStack(ForgeRegistries.ITEMS.getValue(id))));
        EditorRules.register("questweft_ae2:fluid_stock", EditorRules.Kind.FLUID, false, false,
                "questweft.editor.fluid_required", id -> true);
    }
}

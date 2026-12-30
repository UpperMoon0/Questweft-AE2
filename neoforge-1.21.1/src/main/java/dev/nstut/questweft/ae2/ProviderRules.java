package dev.nstut.questweft.ae2;

import dev.nstut.questweft.api.EditorRules;

final class ProviderRules {
    private ProviderRules() {}

    static void register() {
        EditorRules.flag("questweft_ae2:online");
        EditorRules.flag("questweft_ae2:controller");
        for (var metric : new String[]{"online", "controller", "channels", "local_channels", "devices",
                "cpu_count", "cpu_bytes", "coprocessors", "jobs", "power", "power_capacity", "consumption",
                "wireless", "importers", "exporters", "imported_items", "exported_items", "p2p",
                "imported_fluid", "exported_fluid", "wireless_users", "peak_channel_percent", "p2p_channels"})
            EditorRules.noFilter("questweft_ae2:" + metric);
        for (var metric : new String[]{"item_stock", "patterns"})
            EditorRules.register("questweft_ae2:" + metric, EditorRules.Kind.ITEM, false, false,
                    "questweft.editor.item", id -> true);
        for (var metric : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"}) {
            String key = "questweft_ae2:" + metric;
            EditorRules.register(key, EditorRules.Kind.ITEM, true, false, "questweft.editor.item",
                    id -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(id).filter(QuestweftAE2::handled).isPresent());
            EditorRules.itemComponents(key, text -> dev.nstut.questweft.api.StackFilter.parse(text) != null);
        }
        EditorRules.register("questweft_ae2:fluid_stock", EditorRules.Kind.FLUID, false, false,
                "questweft.editor.fluid_required", id -> true);
    }
}

package dev.nstut.questweft.ae2;

import dev.nstut.questweft.api.EditorRules;

final class ProviderRules {
    private ProviderRules() {}

    static void register() {
        for (var metric : new String[]{"completed_job", "delivered_items", "fluid_jobs", "delivered_fluid", "completed_fluid"})
            EditorRules.noInput("questweft_ae2:" + metric);
        EditorRules.flag("questweft_ae2:online");
        EditorRules.flag("questweft_ae2:controller");
        for (var metric : new String[]{"online", "controller", "channels", "local_channels", "devices",
                "cpu_count", "cpu_bytes", "coprocessors", "jobs", "power", "power_capacity", "consumption",
                "imported_fluid", "exported_fluid", "wireless_clients", "external_targets", "p2p_channels",
                "adhoc_free", "peak_channel_percent", "wireless", "importers", "exporters", "imported_items", "exported_items", "p2p"})
            EditorRules.noFilter("questweft_ae2:" + metric);
        for (var metric : new String[]{"cells", "cell_capacity", "cell_used", "cell_percent"}) {
            EditorRules.textFilter("questweft_ae2:" + metric, true, "questweft.editor.item",
                    filter -> filter.isEmpty() || MediumFilter.parse(filter) != null);
            EditorRules.choices("questweft_ae2:" + metric, () -> {
                var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
                return items.stream().filter(MediumFilter::isCell)
                        .map(item -> items.getKey(item).toString()).toList();
            });
        }
        for (var metric : new String[]{"item_stock", "patterns"})
            EditorRules.register("questweft_ae2:" + metric, EditorRules.Kind.ITEM, false, false,
                    "questweft.editor.item", id -> true);
        EditorRules.register("questweft_ae2:fluid_stock", EditorRules.Kind.FLUID, false, false,
                "questweft.editor.fluid_required", id -> true);
    }
}

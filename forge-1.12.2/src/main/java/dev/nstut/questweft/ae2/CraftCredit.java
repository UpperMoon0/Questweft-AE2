package dev.nstut.questweft.ae2;

import dev.nstut.questweft.api.Processing;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.helpers.PatternHelper;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import java.lang.reflect.Field;

public final class CraftCredit {
    private final ItemStack first;
    private final boolean pushed;
    private final ResourceLocation recipe;
    private static final Field RECIPE = recipeField();

    private static Field recipeField() {
        try {
            Field field = PatternHelper.class.getDeclaredField("standardRecipe");
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | SecurityException ignored) {
            return null;
        }
    }

    private CraftCredit(ItemStack first, ResourceLocation recipe, boolean pushed) {
        this.pushed = pushed;
        this.first = first;
        this.recipe = recipe;
    }

    public static CraftCredit capture(ICraftingPatternDetails plan, InventoryCrafting inventory, boolean pushed) {
        if (!(plan instanceof PatternHelper) || !plan.isCraftable()) return null;
        ResourceLocation id = null;
        try {
            Object value = RECIPE == null ? null : RECIPE.get(plan);
            if (value instanceof IRecipe) id = ((IRecipe)value).getRegistryName();
        } catch (IllegalAccessException ignored) {
            // An unavailable ID must never satisfy an explicit recipe filter.
        }
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            ItemStack input = inventory.getStackInSlot(i);
            if (!input.isEmpty()) return new CraftCredit(input.copy(), id, pushed);
        }
        return null;
    }

    public static void finish(ItemStack result, TileEntity source, CraftCredit snapshot) {
        if (snapshot != null && !result.isEmpty()) {
            Processing.record(source, "questweft_ae2:assembly", snapshot, snapshot.recipe, snapshot.first, result);
            if (snapshot.pushed)
                Processing.record(source, "questweft_ae2:requested_assembly", snapshot, snapshot.recipe, snapshot.first, result);
        }
    }
}

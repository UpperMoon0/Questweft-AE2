package dev.nstut.questweft.ae2.mixin;

import appeng.crafting.pattern.AECraftingPattern;
import net.minecraft.world.item.crafting.CraftingRecipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = AECraftingPattern.class, remap = false)
public interface RecipeAccess {
    @Accessor("recipe")
    CraftingRecipe questweft$recipe();
}

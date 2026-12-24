package com.github.alexthe666.iceandfire.recipe;

import com.github.alexthe666.iceandfire.IceAndFire;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeType;
import dev.vladeezyy.iceandfire.platform.Registrar;
import dev.vladeezyy.iceandfire.platform.RegistryEntry;

public class IafRecipeRegistry {
    public static final Registrar<RecipeType<?>> RECIPE_TYPE = Registrar.create(Registries.RECIPE_TYPE, IceAndFire.MODID);
    public static final RegistryEntry<RecipeType<?>, RecipeType<DragonForgeRecipe>> DRAGON_FORGE_TYPE = RECIPE_TYPE.register("dragonforge", () -> dev.vladeezyy.iceandfire.platform.Registrar.recipeType(Identifier.fromNamespaceAndPath(IceAndFire.MODID, "dragonforge")));

    // 26.4: dispensers read the item's dispense_behavior component, the arrows and eggs are ProjectileItems
    // 26.3: brewing recipes are data (data/iceandfire/recipe/brewing: water + shiny scales -> water breathing)
}

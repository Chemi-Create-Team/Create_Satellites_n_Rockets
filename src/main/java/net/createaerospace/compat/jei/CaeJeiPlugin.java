package net.createaerospace.compat.jei;

import java.util.List;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.createaerospace.CreateAerospace;
import net.createaerospace.Spacecraft;
import net.createaerospace.assembly.SatelliteAssemblyRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;

/**
 * Satellite assembly in JEI: the parts in the order the table's arms install them, and the spacecraft. JEI loads this class only
 * when it is installed, so CAE needs no JEI otherwise.
 */
@JeiPlugin
public final class CaeJeiPlugin implements IModPlugin {
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final RecipeType<RecipeHolder<SatelliteAssemblyRecipe>> ASSEMBLY =
        new RecipeType<>(ResourceLocation.fromNamespaceAndPath(CreateAerospace.MOD_ID, "satellite_assembly"), (Class) RecipeHolder.class);

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(CreateAerospace.MOD_ID, "jei_plugin");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Assembly(registration.getJeiHelpers().getGuiHelper()
            .createDrawableItemLike(Spacecraft.SATELLITE_ASSEMBLY_TABLE_ITEM.get())));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(ASSEMBLY, Spacecraft.SATELLITE_ASSEMBLY_TABLE_ITEM.get());
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        registration.addRecipes(ASSEMBLY, level.getRecipeManager().getAllRecipesFor(Spacecraft.SATELLITE_ASSEMBLY.<net.neoforged.neoforge.items.wrapper.RecipeWrapper, SatelliteAssemblyRecipe>getType()));
    }

    private record Assembly(IDrawable icon) implements IRecipeCategory<RecipeHolder<SatelliteAssemblyRecipe>> {
        private static final int WIDTH = 178, HEIGHT = 62, STEP = 19;

        @Override
        public RecipeType<RecipeHolder<SatelliteAssemblyRecipe>> getRecipeType() {
            return ASSEMBLY;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("jei." + CreateAerospace.MOD_ID + ".satellite_assembly");
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public int getWidth() {
            return WIDTH;
        }

        @Override
        public int getHeight() {
            return HEIGHT;
        }

        @Override
        public ResourceLocation getRegistryName(RecipeHolder<SatelliteAssemblyRecipe> recipe) {
            return recipe.id();
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<SatelliteAssemblyRecipe> holder, IFocusGroup focuses) {
            var recipe = holder.value();
            var parts = recipe.getIngredients();
            for (int i = 0; i < parts.size(); i++) {
                builder.addSlot(RecipeIngredientRole.INPUT, 1 + i * STEP, 5).setStandardSlotBackground()
                    .addIngredients(parts.get(i));
            }
            List<net.minecraft.world.item.ItemStack> results = recipe.getRollableResults().stream().map(r -> r.getStack()).toList();
            builder.addSlot(RecipeIngredientRole.OUTPUT, WIDTH - 19, 5).setOutputSlotBackground().addItemStacks(results);
        }

        @Override
        public void draw(RecipeHolder<SatelliteAssemblyRecipe> recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            graphics.drawWordWrap(font, Component.translatable("jei." + CreateAerospace.MOD_ID + ".note.satellite_assembly"),
                1, 28, WIDTH - 2, 0xFF606060);
        }
    }
}

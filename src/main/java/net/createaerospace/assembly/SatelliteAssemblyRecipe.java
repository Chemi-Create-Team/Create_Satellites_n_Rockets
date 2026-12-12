package net.createaerospace.assembly;

import java.util.List;

import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import net.createaerospace.Spacecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;

public final class SatelliteAssemblyRecipe extends StandardProcessingRecipe<RecipeWrapper> {
    public SatelliteAssemblyRecipe(ProcessingRecipeParams params) {
        super(Spacecraft.SATELLITE_ASSEMBLY, params);
    }

    @Override
    public boolean matches(RecipeWrapper input, Level level) {
        if (input.size() != ingredients.size()) {
            return false;
        }
        for (int i = 0; i < input.size(); i++) {
            if (!ingredients.get(i).test(input.getItem(i))) {
                return false;
            }
        }
        return true;
    }

    public boolean accepts(List<ItemStack> installed, ItemStack next) {
        int index = installed.size();
        if (index >= ingredients.size() || !ingredients.get(index).test(next)) {
            return false;
        }
        for (int i = 0; i < index; i++) {
            if (!ingredients.get(i).test(installed.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected int getMaxInputCount() {
        return 8;
    }

    @Override
    protected int getMaxOutputCount() {
        return 1;
    }
}

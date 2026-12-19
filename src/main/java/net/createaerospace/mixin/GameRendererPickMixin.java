package net.createaerospace.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Parts of the dish can be aimed at as its block; see WidePick. */
@Mixin(GameRenderer.class)
public class GameRendererPickMixin {
    @Shadow @Final Minecraft minecraft;

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void aerospace$pickWideParts(float partialTick, CallbackInfo ci) {
        net.createaerospace.client.WidePick.apply(minecraft, partialTick);
    }
}

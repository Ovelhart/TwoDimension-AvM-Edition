package github.amvern.twodimensionalreloaded.client.mixin;

import github.amvern.twodimensionalreloaded.client.access.MouseNormalizedGetter;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Desenha a mira na posicao do mouse. */
@Mixin(Hud.class)
public class HudMixin {
    @Unique private static final Identifier twoDimensional$CROSSHAIR = Identifier.withDefaultNamespace("hud/crosshair");

    @Inject(method = "extractCrosshair", at = @At("HEAD"), cancellable = true)
    private void render2DCrosshair(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        MouseNormalizedGetter mouse = (MouseNormalizedGetter) Minecraft.getInstance().mouseHandler;
        int x = (int) ((1.0 - mouse.twoDimensional$getNormalizedX()) * graphics.guiWidth() / 2.0);
        int y = (int) ((1.0 - mouse.twoDimensional$getNormalizedY()) * graphics.guiHeight() / 2.0);

        graphics.nextStratum();
        graphics.blitSprite(RenderPipelines.CROSSHAIR, twoDimensional$CROSSHAIR, x - 7, y - 7, 15, 15);
        ci.cancel();
    }
}

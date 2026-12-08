package github.amvern.twodimensionalreloaded.client.mixin;

import github.amvern.twodimensionalreloaded.client.TwoDimensionalReloadedClient;
import github.amvern.twodimensionalreloaded.client.config.ClientConfig;
import github.amvern.twodimensionalreloaded.client.config.VisualStyle;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Neblina de profundidade: o fundo vai se misturando com a cor do horizonte. */
@Mixin(AtmosphericFogEnvironment.class)
public class AtmosphericFogEnvironmentMixin {

    @Inject(method = "setupFog", at = @At("TAIL"))
    private void twoDimensional$depthHaze(FogData fogData, Camera camera, ClientLevel level, float renderDistance, DeltaTracker deltaTracker, CallbackInfo ci) {
        ClientConfig config = TwoDimensionalReloadedClient.CONFIG;
        VisualStyle style = config.visualStyle;
        if (style == VisualStyle.OFF || !config.depthFog) return;

        float distance = config.cameraDistance();
        float start = distance + style.fogStart();
        float end = Math.max(start + 8f, Math.min(fogData.environmentalEnd, distance + style.fogEnd()));

        fogData.environmentalStart = start;
        fogData.environmentalEnd = end;
    }
}

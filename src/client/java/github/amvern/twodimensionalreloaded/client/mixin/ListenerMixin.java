package github.amvern.twodimensionalreloaded.client.mixin;

import com.mojang.blaze3d.audio.Listener;
import com.mojang.blaze3d.audio.ListenerTransform;
import github.amvern.twodimensionalreloaded.client.TwoDimensionalReloadedClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * O som e ouvido a partir da camera. Com ela mais longe, os sons sumiriam,
 * entao o "ouvido" volta para os 8 blocos de distancia do mod original.
 */
@Mixin(Listener.class)
public class ListenerMixin {

    @ModifyVariable(method = "setTransform", at = @At("HEAD"), argsOnly = true)
    private ListenerTransform twoDimensional$keepEarsClose(ListenerTransform transform) {
        float extra = TwoDimensionalReloadedClient.CONFIG.cameraDistance() - 8f;
        return new ListenerTransform(
            transform.position().add(transform.forward().scale(extra)),
            transform.forward(),
            transform.up()
        );
    }
}

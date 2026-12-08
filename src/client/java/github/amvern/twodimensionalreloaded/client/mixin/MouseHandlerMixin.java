package github.amvern.twodimensionalreloaded.client.mixin;

import github.amvern.twodimensionalreloaded.client.access.MouseNormalizedGetter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.sdl.SDLMouse;
import org.lwjgl.system.MemoryStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.FloatBuffer;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin implements MouseNormalizedGetter {
    @Shadow @Final private Minecraft minecraft;
    @Unique private double twoDimensional$normalizedX = 0d;
    @Unique private double twoDimensional$normalizedY = 0d;

    @Override
    public double twoDimensional$getNormalizedX() {
        return twoDimensional$normalizedX;
    }

    @Override
    public double twoDimensional$getNormalizedY() {
        return twoDimensional$normalizedY;
    }

    @Inject(method = "turnPlayer", at = @At("HEAD"))
    private void updateNormalizedPos(CallbackInfo ci) {
        double halfWidth = this.minecraft.getWindow().getScreenWidth() / 2.0;
        double halfHeight = this.minecraft.getWindow().getScreenHeight() / 2.0;
        if (halfWidth <= 0 || halfHeight <= 0) return;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer x = stack.mallocFloat(1);
            FloatBuffer y = stack.mallocFloat(1);
            SDLMouse.SDL_GetMouseState(x, y);
            twoDimensional$normalizedX = (halfWidth - x.get(0)) / halfWidth;
            twoDimensional$normalizedY = (halfHeight - y.get(0)) / halfHeight;
        }
    }

    // O cursor fica livre (nao preso no centro) e escondido; a mira segue ele
    @Inject(method = "grabMouse", at = @At("TAIL"))
    private void freeCursorWhileGrabbed(CallbackInfo ci) {
        SDLMouse.SDL_SetWindowRelativeMouseMode(this.minecraft.getWindow().handle(), false);
        SDLMouse.SDL_HideCursor();
    }

    @Inject(method = "releaseMouse", at = @At("TAIL"))
    private void showCursorAgain(CallbackInfo ci) {
        SDLMouse.SDL_ShowCursor();
    }
}

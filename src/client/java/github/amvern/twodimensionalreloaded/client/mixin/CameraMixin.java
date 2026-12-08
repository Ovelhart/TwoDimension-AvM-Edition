package github.amvern.twodimensionalreloaded.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import github.amvern.twodimensionalreloaded.client.TwoDimensionalReloadedClient;
import github.amvern.twodimensionalreloaded.client.access.MouseNormalizedGetter;
import github.amvern.twodimensionalreloaded.client.config.ClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Unique double twoDimensional$xMouseOffset = 0;
    @Unique double twoDimensional$yMouseOffset = 0;
    @Unique double twoDimensional$parallaxX = 0;
    @Unique double twoDimensional$parallaxY = 0;


    @Shadow private boolean detached;
    @Shadow private boolean initialized;
    @Shadow private Level level;
    @Shadow private Entity entity;

    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void move(float forwards, float up, float right);

    // Protege contra frames desenhados antes de Camera.setup(): sem level/entidade a
    // extração do estado da câmera quebra com NullPointerException (crash ao entrar no mundo).
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void twoDimensional$skipUninitializedExtract(CallbackInfo ci) {
        if (this.level == null || this.entity == null) {
            ci.cancel();
        }
    }

    @Inject(method = "alignWithEntity", at = @At("HEAD"), cancellable = true)
    private void twoDimensional$alignWithEntity(float partialTicks, CallbackInfo ci) {
        this.detached = true;

        Vec3 pos = entity.getEyePosition(partialTicks);
        this.setPosition(pos.x, pos.y, pos.z);

        float distance = TwoDimensionalReloadedClient.CONFIG.cameraDistance();

        // Modo ESTAVEL: a camera fica parada olhando reto para o jogador, sem rotacao de
        // parallax e sem deslocamento pelo mouse. (Antes so o deslocamento era desligado, e a
        // rotacao de parallax continuava seguindo o mouse, entao parecia o modo dinamico.)
        if (TwoDimensionalReloadedClient.CONFIG.cameraMode == ClientConfig.CameraMode.STABLE) {
            // zera o estado para que, ao voltar ao dinamico, a camera nao "pule"
            twoDimensional$parallaxX = 0;
            twoDimensional$parallaxY = 0;
            twoDimensional$xMouseOffset = 0;
            twoDimensional$yMouseOffset = 0;

            this.setRotation(0f, 0f);
            this.move(-distance, 0, 0);
            ci.cancel();
            return;
        }

        MouseNormalizedGetter mouse = (MouseNormalizedGetter) Minecraft.getInstance().mouseHandler;

        // Parallax 2D: a camera orbita um pouco em volta do jogador conforme o mouse. A camada
        // jogavel fica parada na tela e as camadas de fundo deslizam, como recortes de papel.
        float parallax = TwoDimensionalReloadedClient.CONFIG.parallax / 100f;
        double px = Mth.clamp(mouse.twoDimensional$getNormalizedX(), -1, 1);
        double py = Mth.clamp(mouse.twoDimensional$getNormalizedY(), -1, 1);
        twoDimensional$parallaxX = Mth.lerp(0.1, twoDimensional$parallaxX, px);
        twoDimensional$parallaxY = Mth.lerp(0.1, twoDimensional$parallaxY, py);
        // camera na esquerda (mouse a esquerda) olha para a direita: yaw positivo; camera acima olha para baixo: pitch positivo
        final float maxDegrees = 8f; // inclinacao maxima com o parallax a 100%
        float yaw = (float) (twoDimensional$parallaxX * maxDegrees * parallax);
        float pitch = (float) (twoDimensional$parallaxY * maxDegrees * parallax);
        this.setRotation(yaw, pitch);

        float mouseOffsetScale = twoDimensional$getMouseOffsetScale((Player) entity);
        double delta = 0.2 - (0.15 * mouseOffsetScale/40);

        twoDimensional$xMouseOffset = Mth.lerp(delta, twoDimensional$xMouseOffset, mouse.twoDimensional$getNormalizedX() * mouseOffsetScale);
        twoDimensional$yMouseOffset = Mth.lerp(delta, twoDimensional$yMouseOffset, mouse.twoDimensional$getNormalizedY() * mouseOffsetScale);

        this.move(-distance, (float) twoDimensional$yMouseOffset, (float) -twoDimensional$xMouseOffset);

        ci.cancel();
    }

    // FOV baixo + camera longe = quase sem perspectiva, mas a cena continua 3D
    @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
    private float twoDimensional$flatLens(float original) {
        return TwoDimensionalReloadedClient.CONFIG.lensFov;
    }

    @Unique
    private float twoDimensional$getMouseOffsetScale(Player player) {
        if(TwoDimensionalReloadedClient.screenPeek.isDown()) return 15;
        if (player == null || !player.isUsingItem()) return 1;

        return switch (player.getUseItem().getItem().getDescriptionId()) {
            case "item.minecraft.bow" -> 10;
            case "item.minecraft.spyglass" -> 40;
            default -> 1;
        };
    }

    @Inject(method = "getFluidInCamera", at = @At("HEAD"), cancellable = true)
    private void getFluidInEye(CallbackInfoReturnable<FogType> cir) {
        if (!this.initialized) {
            cir.setReturnValue(FogType.NONE);
            return;
        }

        if(!TwoDimensionalReloadedClient.CONFIG.renderFogEnvironments) {
            cir.setReturnValue(FogType.NONE);
            return;
        }

        Vec3 playerEyePos = entity.getEyePosition();
        BlockPos eyeBlockPos = BlockPos.containing(playerEyePos);
        FluidState fluidState = level.getFluidState(eyeBlockPos);

        if (fluidState.is(FluidTags.WATER) && playerEyePos.y < eyeBlockPos.getY() + fluidState.getHeight(level, eyeBlockPos)) {
            cir.setReturnValue(FogType.WATER);
            return;
        } else if (level.getBlockState(eyeBlockPos).is(Blocks.POWDER_SNOW)) {
            cir.setReturnValue(FogType.POWDER_SNOW);
            return;
        } else if (fluidState.is(FluidTags.LAVA) && playerEyePos.y < eyeBlockPos.getY() + fluidState.getHeight(level, eyeBlockPos)) {
            cir.setReturnValue(FogType.LAVA);
            return;
        }

        cir.setReturnValue(FogType.NONE);
    }
}
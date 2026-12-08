package github.amvern.twodimensionalreloaded.client.mixin;

import github.amvern.twodimensionalreloaded.client.TwoDimensionalReloadedClient;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mobs (galinhas, vacas, zumbis...) so ficam virados para a esquerda ou para a direita, sem olhar
 * para cima, para baixo, para a camera ou para o fundo. So muda a copia do mob no cliente.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFacingMixin {
    @Unique private boolean twoDimensional$facingEast = true;

    @Inject(method = "tick", at = @At("TAIL"))
    private void twoDimensional$lockFacing(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.level().isClientSide()) return;
        if (!TwoDimensionalReloadedClient.CONFIG.lockMobFacing) return;
        if (self instanceof Player || self instanceof EnderDragon || self instanceof ArmorStand) return;
        if (self.isPassenger()) return;

        // componente X de para onde o corpo aponta (yaw 90 = oeste/-X, yaw -90 = leste/+X).
        // Perto do eixo Z (de frente ou de costas) mantem o lado anterior para nao ficar piscando.
        double sideways = -Math.sin(Math.toRadians(self.yBodyRot));
        if (sideways > 0.5) {
            twoDimensional$facingEast = true;
        } else if (sideways < -0.5) {
            twoDimensional$facingEast = false;
        }

        float yaw = twoDimensional$facingEast ? -90f : 90f;
        self.setYRot(yaw);
        self.yRotO = yaw;
        self.yBodyRot = yaw;
        self.yBodyRotO = yaw;
        self.yHeadRot = yaw;
        self.yHeadRotO = yaw;
        self.setXRot(0f);
        self.xRotO = 0f;
    }
}

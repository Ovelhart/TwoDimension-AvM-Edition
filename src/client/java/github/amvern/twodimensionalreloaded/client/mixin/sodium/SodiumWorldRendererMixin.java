package github.amvern.twodimensionalreloaded.client.mixin.sodium;

import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.mojang.blaze3d.vertex.PoseStack;
import github.amvern.twodimensionalreloaded.utils.Plane;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.SortedSet;
import java.util.function.Consumer;

@Mixin(SodiumWorldRenderer.class)
public class SodiumWorldRendererMixin {

    @Inject(
        method = "extractBlockEntity",
        at = @At("HEAD"),
        cancellable = true
    )
    private void cullExtractBlockEntity(BlockEntity blockEntity, PoseStack poseStack, Camera camera, float tickDelta, Long2ObjectMap<SortedSet<BlockDestructionProgress>> progression, LevelRenderState levelRenderState, boolean global, CallbackInfo ci) {
        if(Plane.shouldCull(blockEntity.getBlockPos())) {
            ci.cancel();
        }
    }

    // A versao anterior chamava o proprio metodo de novo a partir do HEAD (recursao sem fim)
    @ModifyVariable(method = "iterateVisibleBlockEntities", at = @At("HEAD"), argsOnly = true)
    private Consumer<BlockEntity> cullIterateVisibleBlockEntities(Consumer<BlockEntity> consumer) {
        return blockEntity -> {
            if (!Plane.shouldCull(blockEntity.getBlockPos())) {
                consumer.accept(blockEntity);
            }
        };
    }

    /**
     * Corrige os blocos sumindo quando a camera esta dentro (ou atras) de terreno solido.
     * O culling por oclusao do Sodium parte da secao da camera e atravessa so secoes abertas;
     * como este mod esconde as camadas na frente do jogador, o grafo de oclusao nao bate com o
     * que e desenhado e o mundo inteiro some. Sem ele, sobra so o corte pelo frustum.
     */
    @ModifyVariable(method = "setupTerrain", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private boolean twoDimensional$noOcclusionCulling(boolean useOcclusionCulling) {
        return false;
    }
}

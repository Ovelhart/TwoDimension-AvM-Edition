package github.amvern.twodimensionalreloaded.client.mixin.sodium;

import github.amvern.twodimensionalreloaded.client.config.VisualStyle;
import github.amvern.twodimensionalreloaded.client.config.ClientConfig;
import github.amvern.twodimensionalreloaded.client.TwoDimensionalReloadedClient;
import net.caffeinemc.mods.sodium.client.model.quad.properties.ModelQuadFacing;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import github.amvern.twodimensionalreloaded.utils.Plane;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockRenderer.class)
public class BlockRendererMixin {

    @Inject(method = "renderModel", at = @At("HEAD"), cancellable = true)
    private void cullBlocks(BlockStateModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
        if (Plane.shouldCull(pos)) {
            ci.cancel();
        }
    }

    @Inject(method = "processQuad", at = @At("HEAD"), cancellable = true)
    private void cullQuads(MutableQuadViewImpl quad, CallbackInfo ci) {
        BlockPos pos = ((AbstractBlockRenderContextAccessor) this).getPos();
        if (Plane.shouldCull(pos)) {
            ci.cancel();
            return;
        }

        // Nota: aqui havia um corte de todas as faces que nao fossem a frontal (-Z) ("faces
        // chapadas"). Isso causava os "espacos invisiveis": o Sodium ja tinha escondido a frente
        // dos blocos de tras por causa do bloco da frente, e ao remover o topo/lados do bloco
        // da frente sobrava um buraco por onde se via o ceu. Agora todas as faces visiveis sao
        // desenhadas; o efeito "chapado" vem so da lente (FOV baixo) e do sombreamento
        // uniforme da frente (ver styleQuad).
    }

    /**
     * O "visual 2D": faces voltadas para a camera sem sombreamento direcional na camada jogavel,
     * e camadas de fundo cada vez mais escuras. E gravado na malha do chunk.
     */
    @Inject(method = "bufferQuad", at = @At("HEAD"))
    private void styleQuad(MutableQuadViewImpl quad, float[] brightnesses, Material material, CallbackInfo ci) {
        ClientConfig config = TwoDimensionalReloadedClient.CONFIG;
        VisualStyle style = config.visualStyle;
        if (style == VisualStyle.OFF) return;

        int depth = ((AbstractBlockRenderContextAccessor) this).getPos().getZ() - Plane.getIntZ();

        if (depth <= 0) {
            if (config.flatFrontFaces && quad.normalFace() == ModelQuadFacing.NEG_Z) {
                for (int i = 0; i < 4; i++) brightnesses[i] = 1.0f;
            }
            return;
        }

        float strength = config.backgroundStrength / 100f;
        for (int i = 0; i < 4; i++) {
            quad.setColor(i, style.shade(quad.baseColor(i), depth, strength));
        }
    }
}

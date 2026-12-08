package github.amvern.twodimensionalreloaded.util;

import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.SubmitNodeCollector;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import github.amvern.twodimensionalreloaded.client.TwoDimensionalReloadedClient;
import github.amvern.twodimensionalreloaded.client.config.ClientConfig;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

public class BlockPlacementGuide {
    private static final RandomSource RANDOM = RandomSource.create(42L);

    public static void renderPlacementGuide(PoseStack poseStack, SubmitNodeCollector collector) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) return;
        Camera camera = minecraft.gameRenderer.mainCamera();



        HitResult hitResult = player.raycastHitResult(0.0f, player);
        if (hitResult.getType().equals(HitResult.Type.ENTITY)) return;
        BlockHitResult blockHit = (BlockHitResult) hitResult;

        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof BlockItem blockItem)) return;
        Block block = blockItem.getBlock();

        BlockPlaceContext context = new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, stack, blockHit);
        BlockPlaceContext adjacentContext = BlockPlaceContext.at(context, blockHit.getBlockPos(), blockHit.getDirection());
        BlockPos placePos = adjacentContext.getClickedPos();
        Vec3 renderPos = posRelativeToCamera(placePos, camera);

        BlockState stateToPlace = block.getStateForPlacement(context);
        if (stateToPlace == null) stateToPlace = block.defaultBlockState();

        VoxelShape shape = stateToPlace.getShape(level, placePos);
        if (shape.isEmpty()) return;

        AABB blockBox = shape.bounds().move(placePos.getX(), placePos.getY(), placePos.getZ());
        boolean collidesWithEntity = !level.getEntities(null, blockBox).isEmpty();

        boolean placeable = stateToPlace.canSurvive(level, placePos)
            && adjacentContext.canPlace()
            && player.isWithinBlockInteractionRange(placePos, 1)
            && !collidesWithEntity;

        boolean isFullBlockRender = TwoDimensionalReloadedClient.CONFIG.blockRenderMode.equals(ClientConfig.RenderStyle.FULL_BLOCK);
        boolean isOutlineOnlyRender = TwoDimensionalReloadedClient.CONFIG.blockRenderMode.equals(ClientConfig.RenderStyle.OUTLINE_ONLY);
        int outlineColor = placeable ? TwoDimensionalReloadedClient.CONFIG.getPlaceableOutlineColor() : TwoDimensionalReloadedClient.CONFIG.getNonPlaceableOutlineColor();
        int blockColor;
            if(placeable) {
                blockColor= isFullBlockRender
                    ? ARGB.white(1.0f)
                    : TwoDimensionalReloadedClient.CONFIG.getPlaceableBlockColor();
            } else {
                blockColor = isFullBlockRender
                    ? ARGB.color(1.0f, TwoDimensionalReloadedClient.CONFIG.getNonPlaceableBlockColor())
                    : TwoDimensionalReloadedClient.CONFIG.getNonPlaceableBlockColor();
            }

        float outlineWidth = TwoDimensionalReloadedClient.CONFIG.placementOutlineWidth;

        if (TwoDimensionalReloadedClient.CONFIG.shouldRenderPlacementOutline) {
            poseStack.pushPose();
            poseStack.translate(renderPos.x, renderPos.y, renderPos.z);
            collector.submitShapeOutline(poseStack, shape, RenderTypes.lines(), outlineColor, outlineWidth, true);
            poseStack.popPose();
        }

        if(!isOutlineOnlyRender) {
            renderPlacementPreview(minecraft, poseStack, collector, placePos, renderPos, stateToPlace, blockColor);
        }
    }

    private static Vec3 posRelativeToCamera(BlockPos pos, Camera cam) {
        return new Vec3(
            pos.getX() - cam.position().x,
            pos.getY() - cam.position().y,
            pos.getZ() - cam.position().z
        );
    }

    private static void renderPlacementPreview(
            Minecraft minecraft,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            BlockPos placePos,
            Vec3 guideRenderPos,
            BlockState stateToPlace,
            int blockColor
    ) {
        BlockStateModel model = minecraft.getModelManager().getBlockStateModelSet().get(stateToPlace);

        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RANDOM, parts);

        QuadInstance instance = new QuadInstance();
        instance.setLightCoords(LightCoordsUtil.getLightCoords(minecraft.level, placePos));
        instance.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        instance.setColor(blockColor);

        poseStack.pushPose();
        poseStack.translate(guideRenderPos.x, guideRenderPos.y, guideRenderPos.z);

        collector.submitCustomGeometry(poseStack, RenderTypes.translucentMovingBlock(), (pose, buffer) -> {
            for (BlockStateModelPart part : parts) {
                for (Direction dir : Direction.values()) {
                    for (BakedQuad quad : part.getQuads(dir)) {
                        buffer.putBakedQuad(pose, quad, instance);
                    }
                }
                for (BakedQuad quad : part.getQuads(null)) {
                    buffer.putBakedQuad(pose, quad, instance);
                }
            }
        });

        poseStack.popPose();
    }
}

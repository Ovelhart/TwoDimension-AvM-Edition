package github.amvern.twodimensionalreloaded.client;

import net.minecraft.core.BlockPos;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import github.amvern.twodimensionalreloaded.utils.Plane;
import github.amvern.twodimensionalreloaded.client.config.VisualStyle;
import github.amvern.twodimensionalreloaded.TwoDimensionalReloaded;
import github.amvern.twodimensionalreloaded.client.config.ClientConfig;
import github.amvern.twodimensionalreloaded.network.InteractionLayerPayload;
import github.amvern.twodimensionalreloaded.util.BlockPlacementGuide;
import github.amvern.twodimensionalreloaded.utils.LayerMode;

import static github.amvern.twodimensionalreloaded.utils.Plane.PLANE_ENTITY_FLAG;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.serializer.GsonConfigSerializer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import com.mojang.blaze3d.platform.InputConstants;

public class TwoDimensionalReloadedClient implements ClientModInitializer {
    private LayerMode lastMode = LayerMode.BASE;
    public boolean precisionModeEnabled = false;

    public static final KeyMapping.Category UTILITY_CATEGORY =
        new KeyMapping.Category(
            Identifier.fromNamespaceAndPath(TwoDimensionalReloaded.MOD_ID, "utility")
        );

    public static KeyMapping faceAway = KeyMappingHelper.registerKeyMapping(new KeyMapping(
    "key.twodimensionalreloaded.face_away",
        InputConstants.KEY_B,
        UTILITY_CATEGORY
    ));

    public static KeyMapping enablePlacementGuide = KeyMappingHelper.registerKeyMapping(new KeyMapping(
    "key.twodimensionalreloaded.enable_placement_guide",
        InputConstants.KEY_Y,
        UTILITY_CATEGORY
    ));

    public static KeyMapping screenPeek = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.twodimensionalreloaded.screen_peek",
            InputConstants.KEY_Z,
            UTILITY_CATEGORY
    ));

//    public static KeyMapping precisionPlaceMode = KeyMappingHelper.registerKeyMapping(new KeyMapping(
//            "key.twodimensionalreloaded.precision_place_mode",
//            InputConstants.KEY_G,
//            UTILITY_CATEGORY
//    ));

    public static KeyMapping cycleStyle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.twodimensionalreloaded.cycle_style",
            InputConstants.KEY_V,
            UTILITY_CATEGORY
    ));

    public static ClientConfig CONFIG;

    /** O estilo e gravado nas malhas dos chunks, entao precisa reconstruir. */
    public static void rebuildTerrain() {
        SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();
        if (renderer != null) renderer.reload();
    }

    @Override
    public void onInitializeClient() {
        AutoConfig.register(ClientConfig.class, GsonConfigSerializer::new);
        CONFIG = AutoConfig.getConfigHolder(ClientConfig.class).getConfig();

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client)-> {
            Minecraft.getInstance().player.setAttached(PLANE_ENTITY_FLAG, true);
            rebuildTerrain();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.level == null || client.getConnection() == null) return;

            LayerMode mode = faceAway.isDown() ? LayerMode.FACE_AWAY : LayerMode.BASE;

            if(enablePlacementGuide.consumeClick()) {
                TwoDimensionalReloadedClient.CONFIG.renderBlockPlacementGuide = !TwoDimensionalReloadedClient.CONFIG.renderBlockPlacementGuide;
            }

            if (cycleStyle.consumeClick()) {
                VisualStyle[] styles = VisualStyle.values();
                CONFIG.visualStyle = styles[(CONFIG.visualStyle.ordinal() + 1) % styles.length];
                AutoConfig.getConfigHolder(ClientConfig.class).save();
                rebuildTerrain();
            }

//            precisionModeEnabled = precisionPlaceMode.isDown();

            if (mode != lastMode) {
                lastMode = mode;
                ClientPlayNetworking.send(new InteractionLayerPayload(mode));
            }
        });

        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            Player player = Minecraft.getInstance().player;
            if (player != null && CONFIG.renderBlockPlacementGuide && player.getMainHandItem().getItem() instanceof BlockItem) {
                BlockPlacementGuide.renderPlacementGuide(context.poseStack(), context.submitNodeCollector());
            }
        });

        // Esconde o contorno de blocos que nao podem ser usados
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> {
            Player player = Minecraft.getInstance().player;
            if (player == null) return true;
            BlockPos pos = outline.pos();
            return !Plane.shouldCull(pos) && pos.getZ() <= 1 && player.isWithinBlockInteractionRange(pos, 1);
        });
    }
}

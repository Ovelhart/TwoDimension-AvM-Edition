package github.amvern.twodimensionalreloaded.mixin;

import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(StrongholdPieces.class)
public class StrongholdPiecesMixin {

    @ModifyArg(
        method = "findAndCreatePieceFactory",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/structure/structures/StrongholdPieces$PortalRoom;createPiece"
        ),
        index = 4
    )
    private static Direction forceEndPortalRoomDirection(Direction direction) {
        return Direction.WEST;
    }

}
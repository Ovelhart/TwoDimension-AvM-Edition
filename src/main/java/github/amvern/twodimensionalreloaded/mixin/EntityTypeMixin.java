package github.amvern.twodimensionalreloaded.mixin;

import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityType.class)
public class EntityTypeMixin {

    @Inject(method = "getDimensions", at = @At("HEAD"), cancellable = true)
    private void changeBoatDimensions(CallbackInfoReturnable<EntityDimensions> cir) {
        EntityType<?> type = (EntityType<?>)(Object)this;

        //Am I aware of EntityTypeTags.BOAT? Yep.
        if (type == EntityTypes.OAK_BOAT
            || type == EntityTypes.SPRUCE_BOAT
            || type == EntityTypes.BIRCH_BOAT
            || type == EntityTypes.JUNGLE_BOAT
            || type == EntityTypes.ACACIA_BOAT
            || type == EntityTypes.DARK_OAK_BOAT
            || type == EntityTypes.MANGROVE_BOAT
            || type == EntityTypes.CHERRY_BOAT
            || type == EntityTypes.PALE_OAK_BOAT
            || type == EntityTypes.BAMBOO_RAFT

            || type == EntityTypes.OAK_CHEST_BOAT
            || type == EntityTypes.SPRUCE_CHEST_BOAT
            || type == EntityTypes.BIRCH_CHEST_BOAT
            || type == EntityTypes.JUNGLE_CHEST_BOAT
            || type == EntityTypes.ACACIA_CHEST_BOAT
            || type == EntityTypes.DARK_OAK_CHEST_BOAT
            || type == EntityTypes.MANGROVE_CHEST_BOAT
            || type == EntityTypes.CHERRY_CHEST_BOAT
            || type == EntityTypes.PALE_OAK_CHEST_BOAT
            || type == EntityTypes.BAMBOO_CHEST_RAFT

        ){
            cir.setReturnValue(EntityDimensions.fixed(1.0F, 0.5625F));
        }
    }
}
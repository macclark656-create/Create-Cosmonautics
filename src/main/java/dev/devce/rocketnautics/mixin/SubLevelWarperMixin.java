package dev.devce.rocketnautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.devce.rocketnautics.content.physics.SpaceTransitionHandler;
import dev.egg.dimensionalsable.SubLevelWarper;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SubLevelWarper.class, remap = false)
public class SubLevelWarperMixin {

    @WrapOperation(
            method = "teleportAllEntities",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/phys/AABB;inflate(D)Lnet/minecraft/world/phys/AABB;"
            )
    )
    private static AABB rocketnautics$expandEntityDetection(
            AABB box,
            double amount,
            Operation<AABB> original
    ) {
        return original.call(box, amount + SpaceTransitionHandler.WARP_ENTITY_DETECTION_TOLERANCE);
    }
}

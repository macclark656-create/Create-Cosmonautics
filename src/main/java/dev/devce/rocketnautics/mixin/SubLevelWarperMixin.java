package dev.devce.rocketnautics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.devce.rocketnautics.compat.ElectroEnergeticsDimensionTransfer;
import dev.devce.rocketnautics.content.physics.SpaceTransitionHandler;
import dev.egg.dimensionalsable.SubLevelWarper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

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

    /**
     * Electro Energetics stores nodes and wires per dimension. Dimensional Sable
     * preserves plot block positions while moving the plot to another ServerLevel,
     * so migrate that plot's infrastructure after the destination plots are loaded.
     */
    @Inject(
            method = "warpConnectedSubLevels(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Ljava/util/List;Lnet/minecraft/server/level/ServerLevel;Lorg/joml/Vector3d;Lorg/joml/Quaterniond;)I",
            at = @At("RETURN")
    )
    private static void rocketnautics$transferElectroEnergetics(
            ServerSubLevel targetSubLevel,
            List<ServerSubLevel> dependents,
            ServerLevel destination,
            Vector3d position,
            Quaterniond orientationTransform,
            CallbackInfoReturnable<Integer> cir
    ) {
        if (cir.getReturnValue() == null || cir.getReturnValue() <= 0) return;
        ServerLevel source = targetSubLevel.getLevel();
        if (source == destination) return;
        ElectroEnergeticsDimensionTransfer.transfer(source, destination, dependents);
    }
}

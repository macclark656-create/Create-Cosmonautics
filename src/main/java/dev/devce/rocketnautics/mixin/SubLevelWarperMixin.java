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
import java.util.Set;

@Mixin(value = SubLevelWarper.class, remap = false)
public class SubLevelWarperMixin {
    private record Rocketnautics$TransferContext(ServerLevel source, Set<Object> nodes) {}
    private static final ThreadLocal<Rocketnautics$TransferContext> ROCKETNAUTICS$EE_TRANSFER = new ThreadLocal<>();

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

    @Inject(
            method = "warpConnectedSubLevels(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Ljava/util/List;Lnet/minecraft/server/level/ServerLevel;Lorg/joml/Vector3d;Lorg/joml/Quaterniond;)I",
            at = @At("HEAD")
    )
    private static void rocketnautics$captureElectroEnergetics(
            ServerSubLevel targetSubLevel,
            List<ServerSubLevel> dependents,
            ServerLevel destination,
            Vector3d position,
            Quaterniond orientationTransform,
            CallbackInfoReturnable<Integer> cir
    ) {
        ServerLevel source = targetSubLevel.getLevel();
        if (source == destination) {
            ROCKETNAUTICS$EE_TRANSFER.remove();
            return;
        }
        Set<Object> nodes = ElectroEnergeticsDimensionTransfer.captureNodes(source, dependents);
        ROCKETNAUTICS$EE_TRANSFER.set(new Rocketnautics$TransferContext(source, nodes));
    }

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
        Rocketnautics$TransferContext context = ROCKETNAUTICS$EE_TRANSFER.get();
        ROCKETNAUTICS$EE_TRANSFER.remove();
        if (context == null || cir.getReturnValue() == null || cir.getReturnValue() <= 0) return;
        ElectroEnergeticsDimensionTransfer.transfer(context.source(), destination, context.nodes());
    }
}

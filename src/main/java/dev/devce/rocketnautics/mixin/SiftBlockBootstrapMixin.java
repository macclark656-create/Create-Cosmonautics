package dev.devce.rocketnautics.mixin;

import net.neoforged.bus.api.IEventBus;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "mielon.thesift.TheSiftMod", remap = false)
public abstract class SiftBlockBootstrapMixin {
    @Inject(
            method = "<init>(Lnet/neoforged/bus/api/IEventBus;)V",
            at = @At("RETURN"),
            remap = false
    )
    private void rocketnautics$initializeSiftBlocks(IEventBus modEventBus, CallbackInfo ci) {
        try {
            // Force ModBlocks static registration while registries are still open.
            // The Sift queues the constructed blocks in ModRegistration for RegisterEvent.
            Class.forName("mielon.thesift.block.ModBlocks", true, getClass().getClassLoader());
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("The Sift is present, but its ModBlocks class could not be loaded", exception);
        }
    }
}

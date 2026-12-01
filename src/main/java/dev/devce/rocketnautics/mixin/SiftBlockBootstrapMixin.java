package dev.devce.rocketnautics.mixin;

import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "mielon.thesift.TheSiftMod", remap = false)
public abstract class SiftBlockBootstrapMixin {
    /**
     * The Sift 2.0.6 queues its registry entries from ModBlocks' static
     * initializer, but its bootstrap() method is empty. Its client foliage
     * color mixin can otherwise be the first code to touch ModBlocks, which
     * happens after the registries have frozen.
     *
     * Initialize ModBlocks at the start of The Sift's first RegisterEvent
     * callback. The Sift then runs ModRegistration.onRegister(event) in the
     * same callback, so the queued entries are registered during the normal
     * registry phase.
     */
    @Inject(
            method = "registerContent(Lnet/neoforged/neoforge/registries/RegisterEvent;)V",
            at = @At("HEAD"),
            remap = false
    )
    private void rocketnautics$initializeSiftBlocksBeforeRegistration(
            net.neoforged.neoforge.registries.RegisterEvent event,
            CallbackInfo ci
    ) {
        try {
            Class.forName("mielon.thesift.block.ModBlocks", true, getClass().getClassLoader());
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("The Sift is present, but its ModBlocks class could not be loaded", exception);
        }
    }
}

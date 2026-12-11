package local.perplayermemories.regression.mixin;

import com.hypixel.hytale.server.core.HytaleServer;
import local.perplayermemories.regression.RegressionProbe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HytaleServer.class)
public abstract class MixinRegressionServer {
    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void perplayermemoriesRegression$booted(CallbackInfo ci) {
        RegressionProbe.booted((HytaleServer) (Object) this);
    }
}

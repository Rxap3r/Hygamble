package dev.hygamble.mixin;

import dev.hygamble.client.HygambleClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Focus mode: draws the spin instead of the whole HUD, which also covers other mods' HUD elements. */
@Mixin(Hud.class)
abstract class HudMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void hygamble$focus(GuiGraphicsExtractor graphics, DeltaTracker delta, CallbackInfo ci) {
		if (((Hud) (Object) this).isHidden() || !HygambleClient.focused()) return;
		HygambleClient.hud().extract(graphics);
		ci.cancel();
	}
}

package dev.hygamble.mixin;

import dev.hygamble.client.DungeonCards;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the card game instead of a dungeon reward menu, including its tooltips and what other mods add to it. */
@Mixin(Screen.class)
abstract class ScreenMixin {
	@Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("HEAD"), cancellable = true)
	private void hygamble$cards(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		Screen screen = (Screen) (Object) this;
		if (!DungeonCards.covers(screen)) return;
		DungeonCards.extract(screen, graphics, mouseX, mouseY);
		ci.cancel();
	}
}

package dev.hygamble.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hygamble.client.DungeonCards;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Draws the card game instead of a dungeon reward menu, including its tooltips and what other mods add to it. Item
 * lists such as Roughly Enough Items draw around this same call, so the high priority keeps this the outermost.
 */
@Mixin(value = Gui.class, priority = 2000)
abstract class GuiMixin {
	@WrapOperation(method = "extractRenderState", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;extractRenderStateWithTooltipAndSubtitles(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIF)V"))
	private void hygamble$cards(Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, Operation<Void> original) {
		if (DungeonCards.covers(screen)) DungeonCards.extract(screen, graphics, mouseX, mouseY);
		else original.call(screen, graphics, mouseX, mouseY, delta);
	}
}

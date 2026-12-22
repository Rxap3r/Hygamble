package dev.hygamble.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hygamble.client.DungeonCards;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the mouse from a menu behind the cards, and from what other mods add to it. */
@Mixin(value = MouseHandler.class, priority = 2000)
abstract class MouseHandlerMixin {
	@WrapOperation(method = "onButton", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;mouseClicked(Lnet/minecraft/client/input/MouseButtonEvent;Z)Z"))
	private boolean hygamble$click(Screen screen, MouseButtonEvent event, boolean twice, Operation<Boolean> original) {
		return DungeonCards.mouseClicked(screen, event) || original.call(screen, event, twice);
	}

	@WrapOperation(method = "onButton", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;mouseReleased(Lnet/minecraft/client/input/MouseButtonEvent;)Z"))
	private boolean hygamble$release(Screen screen, MouseButtonEvent event, Operation<Boolean> original) {
		return DungeonCards.covers(screen) || original.call(screen, event);
	}

	@WrapOperation(method = "handleAccumulatedMovement", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;mouseDragged(Lnet/minecraft/client/input/MouseButtonEvent;DD)Z"))
	private boolean hygamble$drag(Screen screen, MouseButtonEvent event, double dx, double dy, Operation<Boolean> original) {
		return DungeonCards.covers(screen) || original.call(screen, event, dx, dy);
	}

	@WrapOperation(method = "onScroll", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;mouseScrolled(DDDD)Z"))
	private boolean hygamble$scroll(Screen screen, double x, double y, double dx, double dy, Operation<Boolean> original) {
		return DungeonCards.covers(screen) || original.call(screen, x, y, dx, dy);
	}
}

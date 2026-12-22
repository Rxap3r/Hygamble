package dev.hygamble.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hygamble.client.DungeonCards;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Keeps the keyboard from a menu behind the cards, and from what other mods add to it. */
@Mixin(value = KeyboardHandler.class, priority = 2000)
abstract class KeyboardHandlerMixin {
	@WrapOperation(method = "keyPress", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z"))
	private boolean hygamble$key(Screen screen, KeyEvent event, Operation<Boolean> original) {
		return DungeonCards.keyPressed(screen, event) || original.call(screen, event);
	}

	@WrapOperation(method = "charTyped", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;charTyped(Lnet/minecraft/client/input/CharacterEvent;)Z"))
	private boolean hygamble$type(Screen screen, CharacterEvent event, Operation<Boolean> original) {
		return DungeonCards.covers(screen) || original.call(screen, event);
	}
}

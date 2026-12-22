package dev.hygamble.test.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.hygamble.test.ItemList;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(KeyboardHandler.class)
abstract class ItemListKeyboardMixin {
	@WrapOperation(method = "keyPress", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/Screen;keyPressed(Lnet/minecraft/client/input/KeyEvent;)Z"))
	private boolean hygambleTest$key(Screen screen, KeyEvent event, Operation<Boolean> original) {
		if (ItemList.on) ItemList.inputs++;
		return original.call(screen, event);
	}
}

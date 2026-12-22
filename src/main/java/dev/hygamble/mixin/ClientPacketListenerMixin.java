package dev.hygamble.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.hygamble.client.HygambleClient;
import dev.hygamble.core.Spoilers;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Focus mode: keeps the server's reward jingles quiet until the spin has landed. */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@WrapWithCondition(method = "handleSoundEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V"))
	private boolean hygamble$muteJingle(ClientLevel level, Entity except, double x, double y, double z,
			Holder<SoundEvent> sound, SoundSource source, float volume, float pitch, long seed) {
		return !HygambleClient.muting() || !Spoilers.isJingle(sound.value().location().getPath());
	}
}

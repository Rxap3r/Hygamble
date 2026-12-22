package dev.hygamble.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

final class Sounds {
	private Sounds() {
	}

	static void tick() {
		play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.4F, 0.5F);
	}

	static void win(boolean good) {
		if (good) play(SoundEvents.PLAYER_LEVELUP, 1.2F, 0.7F);
		else play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.8F);
	}

	private static void play(SoundEvent sound, float pitch, float volume) {
		if (HygambleClient.config().sounds) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
		}
	}
}

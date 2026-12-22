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

	static void heartbeat() {
		play(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.6F, 1);
	}

	static void card() {
		play(SoundEvents.BOOK_PAGE_TURN, 1.3F, 0.9F);
	}

	/** @param level -1 for a loss, otherwise how big the win is */
	static void win(int level) {
		if (level < 0) {
			play(SoundEvents.NOTE_BLOCK_BASS.value(), 0.6F, 0.8F);
			return;
		}
		play(SoundEvents.NOTE_BLOCK_PLING.value(), 1.2F + level * 0.2F, 0.7F);
		if (level >= 1) play(SoundEvents.PLAYER_LEVELUP, 1.2F, 0.6F);
		if (level >= 3) play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1, 0.8F);
	}

	private static void play(SoundEvent sound, float pitch, float volume) {
		if (HygambleClient.config().sounds) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
		}
	}
}

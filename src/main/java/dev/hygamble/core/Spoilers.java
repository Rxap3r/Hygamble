package dev.hygamble.core;

/** Sounds servers play as a reward, which would give a drop away before the reveal. */
public final class Spoilers {
	private Spoilers() {
	}

	/** @param sound path of a vanilla sound, without the namespace */
	public static boolean isJingle(String sound) {
		return sound.equals("entity.player.levelup") || sound.equals("entity.experience_orb.pickup")
				|| sound.equals("ui.toast.challenge_complete") || sound.startsWith("block.note_block.")
				|| sound.startsWith("entity.firework_rocket.");
	}
}

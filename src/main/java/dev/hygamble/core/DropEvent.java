package dev.hygamble.core;

/** Something from chat worth animating. {@code face} is only set for dice, {@code tier} only for drops and triggers. */
public record DropEvent(Kind kind, String item, int color, int tier, int face, ItemMode mode) {
	public DropEvent(Kind kind, String item, int color, int tier, int face) {
		this(kind, item, color, tier, face, ItemMode.AUTO);
	}

	public DropEvent with(ItemMode mode) {
		return new DropEvent(kind, item, color, tier, face, mode);
	}

	/** Whether the item can have its own setting. */
	public boolean hasItem() {
		return kind != Kind.DICE && kind != Kind.TRIGGER;
	}

	/** Whether this deserves the slot machine instead of the quick reel. */
	public boolean slots() {
		if (mode == ItemMode.SLOTS) return true;
		if (mode == ItemMode.REEL) return false;
		return switch (kind) {
			case PET, DYE -> true;
			case DROP -> tier >= 3;
			case TRIGGER -> tier >= 2;
			default -> false;
		};
	}

	/** How big the celebration is, 0 to 3. */
	public int level() {
		// Picking the slot machine for an item asks for a real show.
		return mode == ItemMode.SLOTS ? Math.max(2, baseLevel()) : baseLevel();
	}

	private int baseLevel() {
		return switch (kind) {
			case DROP -> new int[] {0, 1, 1, 2, 3}[tier];
			case PET -> 2;
			case DYE -> 3;
			case DICE -> face == 7 ? 3 : face == 6 ? 2 : face > 3 ? 1 : 0;
			case CATCH, CROP -> 0;
			case TRIGGER -> tier;
		};
	}

	public enum Kind { DROP, PET, DYE, DICE, CATCH, CROP, TRIGGER }
}

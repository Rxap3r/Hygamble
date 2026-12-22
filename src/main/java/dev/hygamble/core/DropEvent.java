package dev.hygamble.core;

/** Something from chat worth animating. {@code face} is only set for dice, {@code tier} only for drops and triggers. */
public record DropEvent(Kind kind, String item, int color, int tier, int face) {
	/** Whether this deserves the slot machine instead of the quick reel. */
	public boolean slots() {
		return switch (kind) {
			case PET, DYE -> true;
			case DROP -> tier >= 3;
			case TRIGGER -> tier >= 2;
			default -> false;
		};
	}

	/** How big the celebration is, 0 to 3. */
	public int level() {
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

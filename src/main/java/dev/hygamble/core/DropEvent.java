package dev.hygamble.core;

/** Something from chat worth animating. {@code face} is only set for dice, {@code tier} only for drops. */
public record DropEvent(Kind kind, String item, int color, int tier, int face) {
	public enum Kind { DROP, PET, DYE, DICE, CATCH, CROP, TRIGGER }
}

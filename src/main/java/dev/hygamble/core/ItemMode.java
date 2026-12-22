package dev.hygamble.core;

/** What the player wants for one particular item. */
public enum ItemMode {
	/** Follow the general settings. */
	AUTO("Default"),
	OFF("Off"),
	REEL("Quick reel"),
	SLOTS("Slot machine");

	public final String title;

	ItemMode(String title) {
		this.title = title;
	}

	public ItemMode next() {
		return values()[(ordinal() + 1) % values().length];
	}
}

package dev.hygamble.core;

/** What the player wants for one particular item. */
public enum ItemMode {
	/** Follow the general settings. */
	AUTO("Auto"),
	OFF("Off"),
	REEL("Reel"),
	SLOTS("Slots");

	public final String title;

	ItemMode(String title) {
		this.title = title;
	}

	public ItemMode next() {
		return values()[(ordinal() + 1) % values().length];
	}
}

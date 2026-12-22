package dev.hygamble.client;

import dev.hygamble.core.Theme;
import dev.hygamble.pixel.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A chunky button that sticks out of the panel and sinks in while hovered. */
class ThemedButton extends Button {
	private static final int DEPTH = 3;
	private final boolean selected;
	/** Shown at the bottom of the menu while the mouse is on the button, or null. */
	private String help;

	ThemedButton(int x, int y, int width, String label, boolean selected, OnPress press) {
		super(x, y, width, 20, Component.literal(label), press, DEFAULT_NARRATION);
		this.selected = selected;
	}

	ThemedButton help(String text) {
		help = text;
		return this;
	}

	String help() {
		return help;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		Theme theme = HygambleClient.config().theme;
		int face = selected ? Color.mix(theme.button, theme.trim, 0.45) : theme.button;
		if (!active && !selected) face = Color.mix(face, 0x404048, 0.7);
		boolean pressed = selected || active && isHoveredOrFocused();
		if (pressed && !selected) face = Color.mix(face, 0xFFFFFF, 0.15);
		int down = pressed ? 2 : 0;
		slab(graphics, getX(), getY() + down, getWidth(), getHeight() - DEPTH, DEPTH - down, face,
				pressed ? theme.trim : Color.scale(theme.trim, active ? 0.7 : 0.4));

		// As a plain string, because inactive messages come pre-coloured grey.
		int text = active || selected ? 0xFFFFFF : 0x9A9AA2;
		Font font = Minecraft.getInstance().font;
		String label = getMessage().getString();
		// Shrink long labels instead of letting them run over the edge.
		float size = Math.min(1, (getWidth() - 4F) / Math.max(1, font.width(label)));
		graphics.pose().pushMatrix();
		graphics.pose().translate(getX() + getWidth() / 2F, getY() + 9 + down);
		graphics.pose().scale(size, size);
		graphics.centeredText(font, label, 0, -4, 0xFF000000 | text);
		graphics.pose().popMatrix();
	}

	/** A block seen slightly from above: lit top edge, shaded front below. */
	static void slab(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int depth, int face, int border) {
		int right = x + width;
		int bottom = y + height;
		graphics.fill(x, bottom, right, bottom + depth, 0xFF000000 | Color.scale(border, 0.45));
		graphics.fill(x, y, right, bottom, 0xFF000000 | border);
		graphics.fill(x + 1, y + 1, right - 1, bottom - 1, 0xFF000000 | face);
		graphics.fill(x + 1, y + 1, right - 1, y + 2, 0xFF000000 | Color.mix(face, 0xFFFFFF, 0.3));
		graphics.fill(x + 1, bottom - 3, right - 1, bottom - 1, 0xFF000000 | Color.scale(face, 0.7));
	}
}

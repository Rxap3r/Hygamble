package dev.hygamble.client;

import dev.hygamble.core.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A page within a tab: plain text, underlined while selected. */
final class SubTab extends Button {
	private final boolean selected;

	SubTab(int x, int y, int width, String label, boolean selected, OnPress press) {
		super(x, y, width, 13, Component.literal(label), press, DEFAULT_NARRATION);
		this.selected = selected;
		active = !selected;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		Theme theme = HygambleClient.config().theme;
		int color = selected || isHoveredOrFocused() ? 0xFFFFFFFF : 0xFFA49EB2;
		// As a plain string, because inactive messages come pre-coloured grey.
		graphics.centeredText(Minecraft.getInstance().font, getMessage().getString(), getX() + getWidth() / 2, getY() + 2, color);
		if (selected) graphics.fill(getX() + 4, getY() + 12, getX() + getWidth() - 4, getY() + 13, 0xFF000000 | theme.trim);
	}
}

package dev.hygamble.client;

import dev.hygamble.core.Theme;
import dev.hygamble.pixel.Color;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** A setting with its name on the left and its value on the right. The whole row can be clicked. */
final class SettingRow extends Button {
	static final int HEIGHT = 17;
	private static final int VALUE_WIDTH = 104;
	private static final int SWITCH_WIDTH = 34;

	private enum Kind { SWITCH, CHOICE, ACTION }

	private final Kind kind;
	private final String label;
	private final Supplier<String> value;
	private final Supplier<String> help;
	private final IntConsumer change;
	private int direction = 1;

	private SettingRow(Kind kind, int x, int y, int width, String label, Supplier<String> value, Supplier<String> help,
			IntConsumer change) {
		super(x, y, width, HEIGHT, Component.empty(), b -> { }, DEFAULT_NARRATION);
		this.kind = kind;
		this.label = label;
		this.value = value;
		this.help = help;
		this.change = change;
		update();
	}

	static SettingRow toggle(int x, int y, int width, String label, String help, BooleanSupplier get, Runnable flip) {
		return new SettingRow(Kind.SWITCH, x, y, width, label, () -> get.getAsBoolean() ? "ON" : "OFF", () -> help, d -> flip.run());
	}

	/** @param change receives 1 for the next value and -1 for the one before */
	static SettingRow choice(int x, int y, int width, String label, Supplier<String> help, Supplier<String> value, IntConsumer change) {
		return new SettingRow(Kind.CHOICE, x, y, width, label, value, help, change);
	}

	static SettingRow action(int x, int y, int width, String label, Supplier<String> help, Supplier<String> value, Runnable action) {
		return new SettingRow(Kind.ACTION, x, y, width, label, value, help, d -> action.run());
	}

	String help() {
		return help.get();
	}

	private void update() {
		setMessage(Component.literal(label + ": " + value.get()));
	}

	private int valueLeft() {
		return getX() + getWidth() - 4 - (kind == Kind.SWITCH ? SWITCH_WIDTH : VALUE_WIDTH);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		// The left arrow goes back; everywhere else goes on.
		boolean back = kind == Kind.CHOICE && event.x() >= valueLeft() && event.x() < valueLeft() + VALUE_WIDTH / 3.0;
		direction = back ? -1 : 1;
		super.onClick(event, doubleClick);
		direction = 1;
	}

	@Override
	public void onPress(InputWithModifiers input) {
		change.accept(direction);
		HygambleClient.markDirty();
		update();
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		Theme theme = HygambleClient.config().theme;
		Font font = Minecraft.getInstance().font;
		boolean lit = isHoveredOrFocused();
		int x = getX();
		int y = getY();
		graphics.fill(x, y, x + getWidth(), y + HEIGHT, 0xFF000000 | Color.mix(theme.panel, theme.trim, lit ? 0.22 : 0.07));
		graphics.text(font, label, x + 6, y + 5, 0xFFFFFFFF);

		String text = value.get();
		boolean off = text.equalsIgnoreCase("OFF");
		int face = off ? 0x35303E : kind == Kind.SWITCH ? 0x2E6B35 : theme.button;
		int border = off ? 0x5A5466 : kind == Kind.SWITCH ? 0x55C860 : theme.trim;
		int left = valueLeft();
		int valueWidth = x + getWidth() - 4 - left;
		ThemedButton.slab(graphics, left, y + 1, valueWidth, 13, 2, face, border);
		graphics.centeredText(font, text, left + valueWidth / 2, y + 4, off ? 0xFFB4B0BC : 0xFFFFFFFF);
		if (kind == Kind.CHOICE) {
			int arrow = lit ? 0xFFFFFFFF : 0xFF000000 | Color.mix(theme.trim, 0xFFFFFF, 0.3);
			graphics.text(font, "<", left + 5, y + 4, arrow);
			graphics.text(font, ">", left + valueWidth - 10, y + 4, arrow);
		}
	}
}

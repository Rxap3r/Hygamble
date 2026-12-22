package dev.hygamble.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Design, animation and general options. */
final class SettingsPage extends MenuPage {
	SettingsPage(CasinoScreen menu) {
		super(menu);
	}

	private static final String[] SIZES = {"Full screen", "Big", "Small"};

	@Override
	void init() {
		int[] y = {57};
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Design", () -> "Colours and style of the menu and the animations.",
				() -> config.theme.title, d -> config.theme = config.theme.next()), y);
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Confetti and glow", "Extra confetti, coins and glowing edges for the rarest drops.",
				() -> config.effects, () -> config.effects = !config.effects), y);
		y[0] = 107;
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Size", this::sizeHelp, () -> SIZES[size()], d -> setSize(size() + d)), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Length", () -> "How long the slot machine spins. The reel and dice are shorter.",
				() -> String.format(Locale.ROOT, "%.1f s", config.spinMillis / 1000.0),
				d -> config.spinMillis = 1500 + Math.floorMod((config.spinMillis - 1500) / 500 + d, 14) * 500), y);
		row(SettingRow.action(left + 7, y[0], rowWidth(), "Position", "Drag the animation where you want it and scroll to resize.",
				"Move...", () -> Minecraft.getInstance().gui.setScreen(new MoveScreen())), y);
		y[0] = 175;
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Sounds", "Sounds made by this mod.",
				() -> config.sounds, () -> config.sounds = !config.sounds), y);
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Only on SkyBlock", "Turn off to use the mod on other servers and in single player.",
				() -> config.onlyOnSkyblock, () -> config.onlyOnSkyblock = !config.onlyOnSkyblock), y);
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		heading(graphics, "Look", 47);
		heading(graphics, "Animation", 97);
		heading(graphics, "General", 165);
	}

	@Override
	String help(int mouseX, int mouseY) {
		return "Point at a setting to see what it does.";
	}

	private int size() {
		return config.small ? 2 : config.focus ? 0 : 1;
	}

	private void setSize(int size) {
		int next = Math.floorMod(size, SIZES.length);
		config.small = next == 2;
		config.focus = next == 0;
	}

	private String sizeHelp() {
		return switch (size()) {
			case 0 -> "Hides chat and HUD until the animation is over.";
			case 1 -> "Big animation, with your chat and HUD still visible.";
			default -> "Small in a corner, so you can keep playing.";
		};
	}

	private void heading(GuiGraphicsExtractor graphics, String text, int y) {
		graphics.text(font, text, left + 8, y, 0xFF000000 | config.theme.text);
		graphics.fill(left + 13 + font.width(text), y + 4, right - 8, y + 5, menu.line());
	}
}

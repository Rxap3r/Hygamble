package dev.hygamble.client;

import dev.hygamble.core.Config;
import dev.hygamble.core.Theme;
import dev.hygamble.pixel.Color;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/** The menu: its frame, tabs and help line. Each {@link MenuPage} fills in the rest. */
public final class CasinoScreen extends Screen {
	private enum Tab {
		PLAY("Play"), HISTORY("History"), DROPS("Drops"), SETTINGS("Settings");

		final String title;

		Tab(String title) {
			this.title = title;
		}
	}

	enum Page {
		DICE(Tab.PLAY, "Dice", menu -> new PlayPage(menu, PlayPage.Game.DICE)),
		DYES(Tab.PLAY, "Dyes", menu -> new PlayPage(menu, PlayPage.Game.DYES)),
		SLOTS(Tab.PLAY, "Slots", menu -> new PlayPage(menu, PlayPage.Game.SLOTS)),
		HISTORY(Tab.HISTORY, "Drops", HistoryPage::new),
		DICE_PROFIT(Tab.HISTORY, "Dice profit", DicePage::new),
		TYPES(Tab.DROPS, "Types", TypesPage::new),
		PLACES(Tab.DROPS, "Places", PlacesPage::new),
		ITEMS(Tab.DROPS, "Items", ItemsPage::new),
		DUNGEONS(Tab.DROPS, "Dungeons", DungeonPage::new),
		MINE(Tab.DROPS, "My drops", MyDropsPage::new),
		MISSED(Tab.DROPS, "Unrecognised", MissedPage::new),
		NEW_DROP(Tab.DROPS, null, NewDropPage::new),
		SETTINGS(Tab.SETTINGS, null, SettingsPage::new);

		private final Tab tab;
		/** Name in the second row of tabs, or null if it is not listed there. */
		private final String title;
		private final Function<CasinoScreen, MenuPage> content;

		Page(Tab tab, String title, Function<CasinoScreen, MenuPage> content) {
			this.tab = tab;
			this.title = title;
			this.content = content;
		}

		private static Page first(Tab tab) {
			return Arrays.stream(values()).filter(p -> p.tab == tab).findFirst().orElseThrow();
		}
	}

	private static final String COINS_HELP = "Play coins are only for these games. Win more by playing. "
			+ "If you run out, you get 1,000,000 new ones for free.";

	/** Remembered for the next time the menu is opened. */
	private static Page page = Page.DICE;

	private final Config config = HygambleClient.config();
	/** Shared by the games, as each view owns a texture. */
	final SpinView view = new SpinView("casino");
	private MenuPage content = page.content.apply(this);
	private int left;
	private int right;

	public CasinoScreen() {
		super(Component.literal("Hygamble"));
	}

	@Override
	protected void init() {
		left = Math.max(4, width / 2 - 180);
		right = width - left;
		int tabWidth = (right - left - 12) / Tab.values().length;
		for (Tab tab : Tab.values()) {
			button(left + 7 + tab.ordinal() * tabWidth, 24, tabWidth - 2, tab.title, page.tab == tab, b -> open(Page.first(tab)))
					.active = page.tab != tab || page == Page.NEW_DROP;
		}
		int x = left + 8;
		List<Page> pages = Arrays.stream(Page.values()).filter(p -> p.tab == page.tab && p.title != null).toList();
		int names = pages.stream().mapToInt(p -> font.width(p.title)).sum();
		// Closer together where they would not fit otherwise.
		int space = Math.clamp((right - left - 16 - names) / Math.max(1, pages.size()) - 2, 2, 20);
		for (Page p : pages) {
			int width = font.width(p.title) + space;
			addRenderableWidget(new SubTab(x, 47, width, p.title, page == p || p == Page.MINE && page == Page.NEW_DROP, b -> open(p)));
			x += width + 2;
		}

		content.place(left, right, width, height);
		content.init();
	}

	void open(Page next) {
		page = next;
		content = next.content.apply(this);
		rebuildWidgets();
	}

	/** Builds the buttons of the current page again. */
	void refresh() {
		rebuildWidgets();
	}

	void scrollToEnd() {
		content.scroll = Math.max(0, content.hidden());
		rebuildWidgets();
	}

	<T extends AbstractWidget> T add(T widget) {
		return addRenderableWidget(widget);
	}

	void remove(Button button) {
		removeWidget(button);
	}

	ThemedButton button(int x, int y, int width, String label, boolean selected, Button.OnPress press) {
		return addRenderableWidget(new ThemedButton(x, y, width, label, selected, press));
	}

	@Override
	public void tick() {
		content.tick();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		panel(graphics, mouseX, mouseY);
		content.extract(graphics);
		help(graphics, mouseX, mouseY);
		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	int line() {
		return 0xFF000000 | Color.mix(config.theme.panel, config.theme.trim, 0.3);
	}

	/** One line at the bottom that explains what the mouse is on. */
	private void help(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		String text = content.help(mouseX, mouseY);
		if (text == null) return;
		for (SettingRow row : content.rows) if (row.isHoveredOrFocused()) text = row.help();
		for (SettingRow row : content.rows) if (row.isHovered()) text = row.help();
		for (var child : children()) {
			if (child instanceof ThemedButton button && button.isHovered() && button.help() != null) text = button.help();
		}
		graphics.fill(left + 7, height - 26, right - 7, height - 25, line());
		// Bright while it is about the thing under the mouse, so that it is noticed.
		boolean general = text.equals(content.help(-1, -1));
		MenuPage.fitted(graphics, font, text, left + 9, height - 22, right - left - 18, general ? 0xFFA8A0B8 : 0xFFFFFFFF);
	}

	private void panel(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Theme theme = config.theme;
		ThemedButton.slab(graphics, left - 3, 3, right - left + 6, height - 10, 4, theme.panel, theme.trim);
		graphics.outline(left - 1, 5, right - left + 2, height - 14, 0xFF000000 | Color.scale(theme.trim, 0.45));
		long time = Util.getMillis();
		if (theme == Theme.NEON) {
			// Chasing bulbs along the top and bottom edge.
			int count = (right - left) / 8;
			for (int i = 0; i <= count; i++) {
				boolean on = Math.floorMod(i - time / 130, 3) == 0;
				int x = left + i * (right - left - 2) / count;
				graphics.fill(x, 4, x + 2, 6, on ? 0xFFFFFBD0 : 0xFF9A5A18);
				graphics.fill(x, height - 10, x + 2, height - 8, on ? 0xFFFFFBD0 : 0xFF9A5A18);
			}
		} else {
			// Pulsing gems in the corners.
			int gem = 0xFF000000 | Color.mix(theme.trim, 0xFFFFFF, 0.3 + 0.3 * Math.sin(time / 500.0));
			for (int x : new int[] {left - 5, right - 3}) {
				for (int y : new int[] {1, height - 13}) {
					graphics.fill(x, y, x + 8, y + 8, 0xFF000000 | Color.scale(theme.trim, 0.5));
					graphics.fill(x + 2, y + 2, x + 6, y + 6, gem);
				}
			}
		}

		if (page.tab != Tab.SETTINGS) graphics.fill(left + 7, 60, right - 7, 61, line());
		graphics.text(font, Component.literal("HYGAMBLE").withStyle(ChatFormatting.BOLD), left + 8, 11, 0xFF000000 | theme.text);
		if (content instanceof PlayPage play) {
			String coins = String.format("%,d play coins (?)", play.balance());
			int start = right - 8 - font.width(coins);
			graphics.text(font, coins, start, 11, 0xFFFFD23C);
			if (mouseX >= start - 2 && mouseX < right - 6 && mouseY >= 8 && mouseY < 22) {
				graphics.setTooltipForNextFrame(font, font.split(Component.literal(COINS_HELP), 180), mouseX, 42);
			}
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return content.keyPressed(event) || super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return content.mouseClicked(event) || super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		int next = Math.clamp(content.scroll - (int) Math.signum(vertical), 0, Math.max(0, content.hidden()));
		if (next == content.scroll) return false;
		content.scroll = next;
		content.scrolled();
		return true;
	}

	@Override
	public void removed() {
		HygambleClient.saveIfDirty();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}

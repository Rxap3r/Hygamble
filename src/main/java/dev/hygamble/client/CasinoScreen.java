package dev.hygamble.client;

import dev.hygamble.core.Catalog;
import dev.hygamble.core.CardSpin;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.DiceGame;
import dev.hygamble.core.DiceSpin;
import dev.hygamble.core.DropParser;
import dev.hygamble.core.Entry;
import dev.hygamble.core.ItemMode;
import dev.hygamble.core.ReelSpin;
import dev.hygamble.core.SlotGame;
import dev.hygamble.core.SlotSpin;
import dev.hygamble.core.Spin;
import dev.hygamble.core.Theme;
import dev.hygamble.core.Weighted;
import dev.hygamble.pixel.Color;
import dev.hygamble.pixel.Scenes;
import dev.hygamble.pixel.Sprite;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

/** Play-money games, recent drops, custom drops and the settings. */
public final class CasinoScreen extends Screen {
	private enum Tab {
		DICE("Dice"), DYES("Dyes"), SLOTS("Slots"), RECENT("Recent"), ITEMS("Items"), CUSTOM("Custom"), SETTINGS("Settings");

		final String title;

		Tab(String title) {
			this.title = title;
		}
	}

	private static final int SPIN_MILLIS = 3000;
	private static final long[] BETS = {Config.MIN_BET, 10_000, 100_000, 1_000_000, 10_000_000};
	private static Tab tab = Tab.DICE;
	private static int betIndex = 1;

	private final Config config = HygambleClient.config();
	private final SpinView view = new SpinView("casino");
	private Spin spin;
	private int resultColor;
	private int scroll;
	private String query = "";
	private List<String> shownItems = List.of();
	private final List<Button> itemButtons = new ArrayList<>();
	private final List<Button> playButtons = new ArrayList<>();
	private DiceGame diceGame = DiceGame.ARCHFIEND;
	private int left;
	private int right;
	private long bet;
	private long payout;
	private boolean announced;

	public CasinoScreen() {
		super(Component.literal("Hygamble"));
	}

	@Override
	protected void init() {
		playButtons.clear();
		left = Math.max(4, width / 2 - 180);
		right = width - left;
		int tabWidth = (right - left - 12) / Tab.values().length;
		int x = left + 6;
		for (Tab t : Tab.values()) {
			Button button = button(x, 24, tabWidth - 2, t.title, tab == t, b -> {
				tab = t;
				spin = null;
				scroll = 0;
				rebuildWidgets();
			});
			button.active = tab != t;
			x += tabWidth;
		}

		switch (tab) {
			case DICE -> {
				playButton(-152, 100, "Roll Archfiend", () -> rollDice(DiceGame.ARCHFIEND));
				playButton(52, 100, "Roll High Class", () -> rollDice(DiceGame.HIGH_CLASS));
			}
			case DYES -> playButton(-152, 100, "Roll a dye", this::rollDye);
			case SLOTS -> playButton(-152, 100, "Spin", this::rollSlots);
			case SETTINGS -> initSettings();
			case CUSTOM -> initCustom();
			case ITEMS -> initItems();
			case RECENT -> { }
		}

		if (isGame()) {
			button(width / 2 - 48, height - 30, 18, "-", false, b -> betIndex = Math.max(0, betIndex - 1));
			button(width / 2 + 30, height - 30, 18, "+", false, b -> betIndex = Math.min(BETS.length - 1, betIndex + 1));
		}
	}

	private void initSettings() {
		int[] slot = {0};
		setting(slot, () -> "Design: " + config.theme.title, () -> config.theme = config.theme.next());
		button(width / 2 + 2, 48, 150, "Move spin display", false, b -> minecraft.gui.setScreen(new MoveScreen()));
		slot[0]++;
		toggle(slot, "Full effects", () -> config.effects, v -> config.effects = v);
		setting(slot, () -> String.format(Locale.ROOT, "Spin time: %.1fs", config.spinMillis / 1000.0),
				() -> config.spinMillis = config.spinMillis >= 8000 ? 1500 : config.spinMillis + 500);
		toggle(slot, "Drops", () -> config.drops, v -> config.drops = v);
		setting(slot, () -> "Drops from: " + DropParser.TIERS.get(config.minDropTier).replace("PRAY TO ", ""),
				() -> config.minDropTier = (config.minDropTier + 1) % DropParser.TIERS.size());
		toggle(slot, "Pets", () -> config.pets, v -> config.pets = v);
		toggle(slot, "Dyes", () -> config.dyes, v -> config.dyes = v);
		toggle(slot, "Archfiend dice", () -> config.dice, v -> config.dice = v);
		toggle(slot, "Fishing catches", () -> config.catches, v -> config.catches = v);
		toggle(slot, "Rare crops", () -> config.crops, v -> config.crops = v);
		toggle(slot, "Custom drops", () -> config.customDropsEnabled, v -> config.customDropsEnabled = v);
		setting(slot, () -> "Dungeon cards: " + config.dungeon.title, () -> config.dungeon = config.dungeon.next());
		toggle(slot, "Sounds", () -> config.sounds, v -> config.sounds = v);
		setting(slot, () -> "Spins: " + (config.small ? "Small" : config.focus ? "Hide the rest" : "Keep the HUD"), () -> {
			// Hide the rest, keep the HUD, small, and round again.
			boolean next = !config.small && !config.focus;
			config.focus = config.small;
			config.small = next;
		});
		toggle(slot, "Only on SkyBlock", () -> config.onlyOnSkyblock, v -> config.onlyOnSkyblock = v);
	}

	private void initItems() {
		EditBox search = new EditBox(font, left + 8, height - 30, right - left - 16, 18, Component.literal("Search items"));
		search.setHint(Component.literal("Search items..."));
		search.setValue(query);
		search.setResponder(text -> {
			if (text.equals(query)) return;
			query = text;
			scroll = 0;
			listItems();
		});
		addRenderableWidget(search);
		listItems();
	}

	/** Rebuilds only the buttons, so the search box keeps the cursor while typing. */
	private void listItems() {
		itemButtons.forEach(this::removeWidget);
		itemButtons.clear();
		List<String> items = config.items(query);
		int rows = Math.max(0, (height - 84) / 22);
		shownItems = items.subList(Math.min(scroll, items.size()), Math.min(scroll + rows, items.size()));
		for (int row = 0; row < shownItems.size(); row++) {
			String item = shownItems.get(row);
			itemButtons.add(button(right - 68, 50 + row * 22, 60, config.mode(item).title, config.mode(item) != ItemMode.AUTO, b -> {
				config.setMode(item, config.mode(item).next());
				HygambleClient.markDirty();
				listItems();
			}));
		}
	}

	private void initCustom() {
		for (int row = 0; row < customRows(); row++) {
			CustomDrop drop = config.customDrops.get(row + scroll);
			button(right - 84, 50 + row * 22, 76, drop.slots ? "Slot machine" : "Reel", false, b -> {
				drop.slots = !drop.slots;
				HygambleClient.markDirty();
				rebuildWidgets();
			});
		}
	}

	private int customRows() {
		return Math.min(config.customDrops.size() - scroll, Math.max(0, (height - 78) / 22));
	}

	private void toggle(int[] slot, String label, BooleanSupplier get, Consumer<Boolean> set) {
		setting(slot, () -> label + ": " + (get.getAsBoolean() ? "ON" : "OFF"), () -> set.accept(!get.getAsBoolean()));
	}

	private void setting(int[] slot, Supplier<String> label, Runnable change) {
		int index = slot[0]++;
		button(width / 2 + (index % 2 == 0 ? -152 : 2), 48 + index / 2 * 22, 150, label.get(), false, b -> {
			change.run();
			HygambleClient.markDirty();
			b.setMessage(Component.literal(label.get()));
		});
	}

	private Button button(int x, int y, int width, String label, boolean selected, Button.OnPress press) {
		return addRenderableWidget(new ThemedButton(x, y, width, label, selected, press));
	}

	private void playButton(int offset, int width, String label, Runnable play) {
		playButtons.add(button(this.width / 2 + offset, height - 30, width, label, false, b -> play.run()));
	}

	private boolean isGame() {
		return tab == Tab.DICE || tab == Tab.DYES || tab == Tab.SLOTS;
	}

	private void rollDice(DiceGame game) {
		int face = game.roll(HygambleClient.RANDOM);
		if (!settle(game.payout(face))) return;
		diceGame = game;
		start(new DiceSpin(face, 2600), DiceGame.faceColor(face));
	}

	private void rollDye() {
		Catalog.Dye dye = Weighted.pick(Catalog.DYES, Catalog.Dye::weight, HygambleClient.RANDOM);
		if (!settle(dye.payout())) return;
		start(new ReelSpin(new Entry(dye.name(), dye.color()), Catalog.dyeEntries(), SPIN_MILLIS, HygambleClient.RANDOM),
				dye.color());
	}

	private void rollSlots() {
		SlotGame.Symbol[] result = SlotGame.roll(HygambleClient.RANDOM);
		if (!settle(SlotGame.payout(result[0], result[1], result[2]))) return;
		start(new SlotSpin(Arrays.stream(result).map(SlotGame.Symbol::entry).toList(), SlotGame.ENTRIES, SPIN_MILLIS,
				HygambleClient.RANDOM), result[1].entry().color());
	}

	/** The outcome is booked before the animation, so closing the screen cannot dodge a loss. */
	private boolean settle(double multiplier) {
		if (spinning()) return false;
		long stake = BETS[betIndex];
		long result = config.settle(stake, multiplier);
		if (result < 0) return false;
		bet = stake;
		payout = result;
		HygambleClient.markDirty();
		return true;
	}

	private void start(Spin next, int color) {
		spin = next;
		resultColor = color;
		announced = false;
		next.start(Util.getMillis());
	}

	private boolean spinning() {
		return spin != null && !spin.landed(Util.getMillis());
	}

	private int level() {
		return payout >= bet * 10 ? 3 : payout > bet ? 2 : 0;
	}

	@Override
	public void tick() {
		boolean spinning = spinning();
		if (spin != null) {
			if (spin.pollStep(Util.getMillis())) Sounds.tick();
			if (!spinning && !announced) {
				announced = true;
				Sounds.win(payout > bet ? level() : -1);
			}
		}
		if (!spinning && config.coins < Config.MIN_BET) {
			config.coins = Config.STARTING_COINS;
			HygambleClient.markDirty();
			HygambleClient.show(Component.literal("[Hygamble] You went broke. Here is another million play coins.")
					.withColor(0xFFAA00));
		}
		for (Button button : playButtons) button.active = !spinning && BETS[betIndex] <= config.coins;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		panel(graphics);
		if (isGame()) extractGame(graphics);
		else if (tab == Tab.RECENT) extractRecent(graphics);
		else if (tab == Tab.CUSTOM) extractCustom(graphics);
		else if (tab == Tab.ITEMS) extractItems(graphics);
		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	private void panel(GuiGraphicsExtractor graphics) {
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

		// Do not give the result away through the balance while still spinning.
		long balance = spinning() ? config.coins - payout : config.coins;
		graphics.text(font, Component.literal("HYGAMBLE").withStyle(ChatFormatting.BOLD), left + 8, 11, 0xFF000000 | theme.text);
		String coins = String.format("%,d play coins", balance);
		graphics.text(font, coins, right - 8 - font.width(coins), 11, 0xFFFFD23C);
	}

	private void extractGame(GuiGraphicsExtractor graphics) {
		int top = 47;
		int bottom = height - 46;
		int floor = Color.scale(config.theme.panel, 0.55);
		graphics.fillGradient(left + 6, top, right - 6, bottom, 0xFF000000 | floor,
				0xFF000000 | Color.mix(config.theme.panel, config.theme.glow, 0.25));

		if (spin == null) {
			graphics.centeredText(font, "Play money only. Pick a bet and roll.", width / 2, (top + bottom) / 2 - 4, 0xFFAAAAAA);
		} else {
			float scale = Math.min((bottom - top) / (float) Scenes.STAGE, 1.5F);
			graphics.pose().pushMatrix();
			graphics.pose().translate(width / 2F - Scenes.WIDTH * scale / 2, top);
			graphics.pose().scale(scale, scale);
			view.extract(graphics, scale, spin, level(), resultColor, null, 0, Util.getMillis());
			graphics.pose().popMatrix();
			if (!spinning()) {
				graphics.centeredText(font, resultText(), width / 2, height - 42,
						payout > bet ? 0xFF55FF55 : payout == bet ? 0xFFFFFFFF : 0xFFFF5555);
			}
		}
		graphics.centeredText(font, shortNumber(BETS[betIndex]), width / 2, height - 25, 0xFFFFFFFF);
	}

	private static String shortNumber(long value) {
		return "Bet " + (value >= 1_000_000 ? value / 1_000_000 + "M" : value / 1000 + "K");
	}

	private String resultText() {
		String what = switch (spin) {
			case DiceSpin dice -> diceGame.title + " rolled " + dice.result() + ": ";
			case ReelSpin reel -> reel.winner().label() + ": ";
			case SlotSpin slots -> "";
			case CardSpin cards -> "";
		};
		return what + (payout == 0 ? "lost your bet" : String.format("paid %,d", payout));
	}

	private int recentColumns() {
		return Math.max(1, (right - left - 12) / 58);
	}

	private void extractRecent(GuiGraphicsExtractor graphics) {
		if (config.history.isEmpty()) {
			graphics.centeredText(font, "Your real drops will show up here.", width / 2, height / 2, 0xFFAAAAAA);
			return;
		}
		int columns = recentColumns();
		int startX = left + (right - left - columns * 58) / 2 + 1;
		long now = System.currentTimeMillis();
		for (int i = scroll * columns; i < config.history.size(); i++) {
			int x = startX + i % columns * 58;
			int y = 49 + (i / columns - scroll) * 58;
			if (y + 56 > height - 12) break;
			Config.Drop drop = config.history.get(i);
			ThemedButton.slab(graphics, x, y, 56, 52, 3, Color.mix(config.theme.panel, drop.color, 0.22), drop.color);
			icon(graphics, Icons.get(drop.name), x + 16, y + 4, 1.5F);
			var lines = font.split(Component.literal(drop.name), 104);
			small(graphics, lines.getFirst(), x + 28, y + 32, 0xFFFFFFFF);
			if (lines.size() > 1) small(graphics, lines.get(1), x + 28, y + 37, 0xFFFFFFFF);
			small(graphics, Component.literal(ago(now - drop.time)).getVisualOrderText(), x + 28, y + 43, 0xFFAAAAAA);
		}
	}

	/** Half-size text, centred. */
	private void small(GuiGraphicsExtractor graphics, FormattedCharSequence text, int x, int y, int color) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(0.5F, 0.5F);
		graphics.text(font, text, -font.width(text) / 2, 0, color);
		graphics.pose().popMatrix();
	}

	/** Draws the same picture the spins use, with a drop shadow for depth. */
	private static void icon(GuiGraphicsExtractor graphics, Sprite sprite, int x, int y, float size) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(size, size);
		for (int pass = 0; pass < 2; pass++) {
			for (int i = 0; i < Sprite.SIZE * Sprite.SIZE; i++) {
				int px = i % Sprite.SIZE;
				int py = i / Sprite.SIZE;
				int color = sprite.at(px, py);
				if (color == 0) continue;
				if (pass == 0) graphics.fill(px + 1, py + 1, px + 2, py + 2, 0xFF0B0810);
				else graphics.fill(px, py, px + 1, py + 1, color);
			}
		}
		graphics.pose().popMatrix();
	}

	private static String ago(long millis) {
		long minutes = Math.max(0, millis / 60_000);
		if (minutes < 1) return "just now";
		if (minutes < 60) return minutes + "m ago";
		return minutes < 1440 ? minutes / 60 + "h ago" : minutes / 1440 + "d ago";
	}

	private void extractItems(GuiGraphicsExtractor graphics) {
		for (int row = 0; row < shownItems.size(); row++) {
			String item = shownItems.get(row);
			int y = 50 + row * 22;
			ItemMode mode = config.mode(item);
			icon(graphics, Icons.get(item), left + 8, y, 1);
			graphics.text(font, item, left + 30, y + 5, mode == ItemMode.OFF ? 0xFF777780 : 0xFFFFFFFF);
		}
		if (shownItems.isEmpty()) {
			graphics.centeredText(font, "Not known yet. Add it with /gamble item slots <name>", width / 2, height / 2, 0xFFAAAAAA);
		}
	}

	private void extractCustom(GuiGraphicsExtractor graphics) {
		for (int row = 0; row < customRows(); row++) {
			CustomDrop drop = config.customDrops.get(row + scroll);
			int y = 50 + row * 22;
			icon(graphics, Icons.get(drop.name), left + 8, y, 1);
			graphics.text(font, drop.name + " x" + drop.found, left + 30, y, 0xFF000000 | drop.color);
			graphics.text(font, String.format("1 in %,d per %s", drop.oneIn, drop.source.name().toLowerCase(Locale.ROOT)),
					left + 30, y + 10, 0xFFAAAAAA);
		}
		graphics.centeredText(font, "/gamble custom add <source> <1 in N> <name>", width / 2, height - 22, 0xFFAAAAAA);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		int rows = switch (tab) {
			case RECENT -> (config.history.size() + recentColumns() - 1) / recentColumns();
			case CUSTOM -> config.customDrops.size();
			case ITEMS -> config.items(query).size();
			default -> 0;
		};
		int next = Math.clamp(scroll - (int) Math.signum(vertical), 0, Math.max(0, rows - 1));
		if (next == scroll) return false;
		scroll = next;
		if (tab == Tab.CUSTOM) rebuildWidgets();
		if (tab == Tab.ITEMS) listItems();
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

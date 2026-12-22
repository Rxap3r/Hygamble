package dev.hygamble.client;

import dev.hygamble.core.Catalog;
import dev.hygamble.core.CardSpin;
import dev.hygamble.core.Config;
import dev.hygamble.core.CustomDrop;
import dev.hygamble.core.DiceGame;
import dev.hygamble.core.DiceSpin;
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
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

/** The menu: play-money games, recent drops, what spins, and the settings. */
public final class CasinoScreen extends Screen {
	private enum Tab {
		PLAY("Play"), HISTORY("History"), DROPS("Drops"), SETTINGS("Settings");

		final String title;

		Tab(String title) {
			this.title = title;
		}
	}

	private enum Page {
		DICE(Tab.PLAY, "Dice"), DYES(Tab.PLAY, "Dyes"), SLOTS(Tab.PLAY, "Slots"),
		HISTORY(Tab.HISTORY, null),
		TYPES(Tab.DROPS, "Types"), ITEMS(Tab.DROPS, "Items"), MINE(Tab.DROPS, "My drops"), NEW_DROP(Tab.DROPS, null),
		SETTINGS(Tab.SETTINGS, null);

		final Tab tab;
		/** Name in the second row of tabs, or null if it is not listed there. */
		final String title;

		Page(Tab tab, String title) {
			this.tab = tab;
			this.title = title;
		}

		static Page first(Tab tab) {
			return Arrays.stream(values()).filter(p -> p.tab == tab).findFirst().orElseThrow();
		}
	}

	/** Where the content starts on pages with and without a second row of tabs. */
	private static final int CONTENT = 65;
	private static final int ROW = 18;
	private static final int LIST_ROW = 21;
	private static final int[] ODDS = {10, 50, 100, 250, 500, 1000, 2500, 5000, 10_000, 25_000, 50_000, 100_000, 1_000_000};
	private static final int[] COLORS = {0xFF55FF, 0xFFAA00, 0x55FFFF, 0x55FF55, 0xFF5555, 0xFFFF55, 0x5555FF, 0xFFFFFF};
	private static final String[] COLOR_NAMES = {"Pink", "Gold", "Aqua", "Green", "Red", "Yellow", "Blue", "White"};
	private static final int SPIN_MILLIS = 3000;
	private static final long[] BETS = {Config.MIN_BET, 10_000, 100_000, 1_000_000, 10_000_000};
	private static Page page = Page.DICE;
	private static int betIndex = 1;

	private final Config config = HygambleClient.config();
	private final SpinView view = new SpinView("casino");
	private Spin spin;
	private int resultColor;
	private int scroll;
	private String query = "";
	private List<String> shownItems = List.of();
	private final List<Button> itemButtons = new ArrayList<>();
	private final List<SettingRow> rows = new ArrayList<>();
	/** The drop being made on its own page. */
	private CustomDrop draft = new CustomDrop();
	/** Asked to be deleted once; a second click does it. */
	private CustomDrop doomed;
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
		itemButtons.clear();
		rows.clear();
		left = Math.max(4, width / 2 - 180);
		right = width - left;
		int tabWidth = (right - left - 12) / Tab.values().length;
		for (Tab tab : Tab.values()) {
			button(left + 7 + tab.ordinal() * tabWidth, 24, tabWidth - 2, tab.title, page.tab == tab, b -> open(Page.first(tab)))
					.active = page.tab != tab || page == Page.NEW_DROP;
		}
		int x = left + 8;
		for (Page p : Page.values()) {
			if (p.tab != page.tab || p.title == null) continue;
			int width = font.width(p.title) + 20;
			addRenderableWidget(new SubTab(x, 47, width, p.title, page == p || p == Page.MINE && page == Page.NEW_DROP, b -> open(p)));
			x += width + 2;
		}

		switch (page) {
			case DICE -> {
				playButton(-152, 100, "Roll Archfiend", () -> rollDice(DiceGame.ARCHFIEND));
				playButton(52, 100, "Roll High Class", () -> rollDice(DiceGame.HIGH_CLASS));
			}
			case DYES -> playButton(-152, 100, "Roll a dye", this::rollDye);
			case SLOTS -> playButton(-152, 100, "Spin", this::rollSlots);
			case TYPES -> initTypes();
			case ITEMS -> initItems();
			case MINE -> initMine();
			case NEW_DROP -> initNewDrop();
			case SETTINGS -> initSettings();
			case HISTORY -> { }
		}

		if (isGame()) {
			button(width / 2 - 48, height - 30, 18, "-", false, b -> betIndex = Math.max(0, betIndex - 1));
			button(width / 2 + 30, height - 30, 18, "+", false, b -> betIndex = Math.min(BETS.length - 1, betIndex + 1));
		}
	}

	private void open(Page next) {
		page = next;
		spin = null;
		scroll = 0;
		doomed = null;
		rebuildWidgets();
	}

	private void initSettings() {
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
				"Move...", () -> minecraft.gui.setScreen(new MoveScreen())), y);
		y[0] = 175;
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Sounds", "Sounds made by this mod.",
				() -> config.sounds, () -> config.sounds = !config.sounds), y);
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), "Only on SkyBlock", "Turn off to use the mod on other servers and in single player.",
				() -> config.onlyOnSkyblock, () -> config.onlyOnSkyblock = !config.onlyOnSkyblock), y);
	}

	private static final String[] SIZES = {"Full screen", "Big", "Small"};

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

	private void initTypes() {
		int[] y = {CONTENT};
		List<String> levels = List.of("Off", "All", "Very rare +", "Crazy rare +", "Insane +", "RNGesus only");
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Rare drops", () -> "Which RARE DROP! messages spin. Lower ones just appear in chat.",
				() -> levels.get(config.drops ? config.minDropTier + 1 : 0), d -> {
					int level = Math.floorMod((config.drops ? config.minDropTier + 1 : 0) + d, levels.size());
					config.drops = level > 0;
					if (level > 0) config.minDropTier = level - 1;
				}), y);
		type(y, "Pets", "Pets that drop for you.", () -> config.pets, () -> config.pets = !config.pets);
		type(y, "Dyes", "Dyes you find yourself, not those of other players.", () -> config.dyes, () -> config.dyes = !config.dyes);
		type(y, "Archfiend Dice", "Rolls of your Archfiend and High Class Dice.", () -> config.dice, () -> config.dice = !config.dice);
		type(y, "Fishing treasure", "Good, great and outstanding catches.", () -> config.catches, () -> config.catches = !config.catches);
		type(y, "Rare crops", "RARE CROP! messages while farming.", () -> config.crops, () -> config.crops = !config.crops);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Dungeon chests", () -> switch (config.dungeon) {
			case EVERY_RUN -> "Three cards to open, once per run and for great loot.";
			case GREAT_ONLY -> "Three cards to open, only if there is great loot inside.";
			case OFF -> "Reward chests open normally.";
		}, () -> config.dungeon.title, d -> config.dungeon = d > 0 ? config.dungeon.next() : config.dungeon.next().next()), y);
		type(y, "My own drops", "Made-up drops from the My drops page.",
				() -> config.customDropsEnabled, () -> config.customDropsEnabled = !config.customDropsEnabled);
	}

	private void type(int[] y, String label, String help, BooleanSupplier get, Runnable flip) {
		row(SettingRow.toggle(left + 7, y[0], rowWidth(), label, help, get, flip), y);
	}

	private void row(SettingRow row, int[] y) {
		rows.add(addRenderableWidget(row));
		y[0] += ROW;
	}

	private int rowWidth() {
		return right - left - 14;
	}

	private void initItems() {
		EditBox search = new EditBox(font, left + 8, height - 47, right - left - 16, 18, Component.literal("Search items"));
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
		shownItems = items.subList(Math.min(scroll, items.size()), Math.min(scroll + listRows(), items.size()));
		for (int row = 0; row < shownItems.size(); row++) {
			String item = shownItems.get(row);
			itemButtons.add(button(right - 100, CONTENT + row * LIST_ROW, 84, config.mode(item).title, config.mode(item) != ItemMode.AUTO, b -> {
				config.setMode(item, config.mode(item).next());
				HygambleClient.markDirty();
				listItems();
			}));
		}
		if (items.isEmpty()) {
			itemButtons.add(button(width / 2 - 60, CONTENT + 36, 120, "Add this item", false, b -> {
				if (config.see(query)) HygambleClient.markDirty();
				listItems();
			}));
		}
	}

	private int listRows() {
		return Math.max(1, (height - 50 - CONTENT) / LIST_ROW);
	}

	private void initMine() {
		for (int row = 0; row < customRows(); row++) {
			CustomDrop drop = config.customDrops.get(row + scroll);
			int y = CONTENT + row * LIST_ROW;
			button(right - 146, y, 84, drop.slots ? "Slot machine" : "Reel", false, b -> {
				drop.slots = !drop.slots;
				HygambleClient.markDirty();
				rebuildWidgets();
			});
			button(right - 60, y, 44, drop == doomed ? "Sure?" : "Delete", drop == doomed, b -> {
				if (drop == doomed) {
					config.customDrops.remove(drop);
					scroll = Math.max(0, Math.min(scroll, config.customDrops.size() - listRows()));
					HygambleClient.markDirty();
				}
				doomed = drop == doomed ? null : drop;
				rebuildWidgets();
			});
		}
		button(width / 2 - 60, height - 48, 120, "New drop...", false, b -> {
			draft = new CustomDrop();
			draft.source = CustomDrop.Source.KILL;
			open(Page.NEW_DROP);
		});
	}

	private void initNewDrop() {
		EditBox name = new EditBox(font, left + 8, CONTENT, right - left - 16, 18, Component.literal("Name"));
		name.setHint(Component.literal("Name of your drop..."));
		name.setMaxLength(40);
		name.setValue(draft.name);
		addRenderableWidget(name);
		int[] y = {CONTENT + 23};
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Comes from", () -> "What you have to do for a chance to get it.",
				() -> sourceName(draft.source), d -> {
					CustomDrop.Source[] all = CustomDrop.Source.values();
					draft.source = all[Math.floorMod(draft.source.ordinal() + d, all.length)];
				}), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Chance", () -> "How rare it is, each time you do that.",
				() -> String.format("1 in %,d", draft.oneIn), d -> draft.oneIn = step(ODDS, draft.oneIn, d)), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Colour", () -> "Colour of its name and the light behind it.",
				() -> COLOR_NAMES[indexOf(COLORS, draft.color)], d -> draft.color = step(COLORS, draft.color, d)), y);
		row(SettingRow.choice(left + 7, y[0], rowWidth(), "Animation", () -> "The quick card reel or the big slot machine.",
				() -> draft.slots ? "Slot machine" : "Reel", d -> draft.slots = !draft.slots), y);

		Button create = button(width / 2 - 102, height - 48, 100, "Create", false, b -> {
			draft.name = draft.name.strip();
			config.customDrops.add(draft);
			HygambleClient.markDirty();
			open(Page.MINE);
			scroll = Math.max(0, config.customDrops.size() - listRows());
			rebuildWidgets();
		});
		create.active = !draft.name.isBlank();
		name.setResponder(text -> {
			draft.name = text;
			create.active = !text.isBlank();
		});
		button(width / 2 + 2, height - 48, 100, "Cancel", false, b -> open(Page.MINE));
	}

	private static int step(int[] values, int current, int direction) {
		return values[Math.floorMod(indexOf(values, current) + direction, values.length)];
	}

	private static int indexOf(int[] values, int value) {
		for (int i = 0; i < values.length; i++) if (values[i] == value) return i;
		return 0;
	}

	private static String sourceName(CustomDrop.Source source) {
		return switch (source) {
			case ANY -> "Anything";
			case KILL -> "Kills";
			case BLOCK -> "Breaking blocks";
			case FISH -> "Fishing";
			case SLAYER -> "Slayer bosses";
			case DUNGEON -> "Dungeon runs";
		};
	}

	private int customRows() {
		return Math.max(0, Math.min(config.customDrops.size() - scroll, listRows()));
	}

	private Button button(int x, int y, int width, String label, boolean selected, Button.OnPress press) {
		return addRenderableWidget(new ThemedButton(x, y, width, label, selected, press));
	}

	private void playButton(int offset, int width, String label, Runnable play) {
		playButtons.add(button(this.width / 2 + offset, height - 30, width, label, false, b -> play.run()));
	}

	private boolean isGame() {
		return page.tab == Tab.PLAY;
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
		switch (page) {
			case DICE, DYES, SLOTS -> extractGame(graphics);
			case HISTORY -> extractRecent(graphics);
			case ITEMS -> extractItems(graphics);
			case MINE -> extractCustom(graphics);
			case SETTINGS -> {
				heading(graphics, "Look", 47);
				heading(graphics, "Animation", 97);
				heading(graphics, "General", 165);
			}
			case TYPES, NEW_DROP -> { }
		}
		if (page.tab != Tab.PLAY && page != Page.HISTORY) help(graphics, mouseX, mouseY);
		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	private void heading(GuiGraphicsExtractor graphics, String text, int y) {
		graphics.text(font, text, left + 8, y, 0xFF000000 | config.theme.text);
		graphics.fill(left + 13 + font.width(text), y + 4, right - 8, y + 5, line());
	}

	private int line() {
		return 0xFF000000 | Color.mix(config.theme.panel, config.theme.trim, 0.3);
	}

	/** One line at the bottom that explains what the mouse is on. */
	private void help(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		String text = switch (page) {
			case ITEMS -> "Default follows the Types page. Click a button to change it.";
			case MINE -> "Made-up drops, just for fun. They exist only in this mod.";
			case NEW_DROP -> "Give it a name, then choose how to get it.";
			default -> "Point at a setting to see what it does.";
		};
		for (SettingRow row : rows) if (row.isHoveredOrFocused()) text = row.help();
		for (SettingRow row : rows) if (row.isHovered()) text = row.help();
		if (page == Page.ITEMS && mouseX >= left && mouseX < right) {
			int row = (mouseY - CONTENT) / LIST_ROW;
			if (mouseY >= CONTENT && row < shownItems.size()) {
				text = switch (config.mode(shownItems.get(row))) {
					case AUTO -> "Default: follows the Types page.";
					case OFF -> "Off: never spins, just a chat message.";
					case REEL -> "Reel: always spins, with the quick card reel.";
					case SLOTS -> "Slot machine: always spins, with the big show.";
				};
			}
		}
		graphics.fill(left + 7, height - 26, right - 7, height - 25, line());
		// Shrink long lines on narrow windows.
		float size = Math.min(1, (right - left - 18F) / Math.max(1, font.width(text)));
		graphics.pose().pushMatrix();
		graphics.pose().translate(left + 9, height - 22);
		graphics.pose().scale(size, size);
		graphics.text(font, text, 0, 0, 0xFFA8A0B8);
		graphics.pose().popMatrix();
	}

	/** Shows how far a list is scrolled, if it does not fit. */
	private void scrollbar(GuiGraphicsExtractor graphics, int top, int bottom, int shown, int total) {
		if (total <= shown) return;
		int length = Math.max(8, (bottom - top) * shown / total);
		int y = top + (bottom - top - length) * scroll / (total - shown);
		graphics.fill(right - 10, top, right - 7, bottom, line());
		graphics.fill(right - 10, y, right - 7, y + length, 0xFF000000 | config.theme.trim);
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

		if (page.tab == Tab.PLAY || page.tab == Tab.DROPS) graphics.fill(left + 7, 60, right - 7, 61, line());
		graphics.text(font, Component.literal("HYGAMBLE").withStyle(ChatFormatting.BOLD), left + 8, 11, 0xFF000000 | theme.text);
		if (!isGame()) return;
		// Do not give the result away through the balance while still spinning.
		long balance = spinning() ? config.coins - payout : config.coins;
		String coins = String.format("%,d play coins", balance);
		graphics.text(font, coins, right - 8 - font.width(coins), 11, 0xFFFFD23C);
	}

	private void extractGame(GuiGraphicsExtractor graphics) {
		int top = 63;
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
			graphics.centeredText(font, "Your drops will show up here.", width / 2, height / 2, 0xFFAAAAAA);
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
			int y = CONTENT + row * LIST_ROW;
			icon(graphics, Icons.get(item), left + 9, y + 1, 1);
			graphics.text(font, item, left + 31, y + 5, config.mode(item) == ItemMode.OFF ? 0xFF777780 : 0xFFFFFFFF);
		}
		if (shownItems.isEmpty()) {
			graphics.centeredText(font, "Not on the list yet.", width / 2, CONTENT + 20, 0xFFAAAAAA);
		}
		scrollbar(graphics, CONTENT, CONTENT + listRows() * LIST_ROW - 3, listRows(), config.items(query).size());
	}

	private void extractCustom(GuiGraphicsExtractor graphics) {
		for (int row = 0; row < customRows(); row++) {
			CustomDrop drop = config.customDrops.get(row + scroll);
			int y = CONTENT + row * LIST_ROW;
			icon(graphics, Icons.get(drop.name), left + 9, y + 1, 1);
			graphics.text(font, font.plainSubstrByWidth(drop.name, right - left - 184), left + 31, y, 0xFF000000 | drop.color);
			graphics.text(font, String.format("%s, 1 in %,d, found %,d", sourceName(drop.source), drop.oneIn, drop.found),
					left + 31, y + 10, 0xFFAAAAAA);
		}
		if (config.customDrops.isEmpty()) {
			graphics.centeredText(font, "You have no drops of your own yet.", width / 2, CONTENT + 40, 0xFFAAAAAA);
		}
		scrollbar(graphics, CONTENT, CONTENT + listRows() * LIST_ROW - 3, listRows(), config.customDrops.size());
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		int hidden = switch (page) {
			case HISTORY -> (config.history.size() + recentColumns() - 1) / recentColumns() - Math.max(1, (height - 61) / 58);
			case MINE -> config.customDrops.size() - listRows();
			case ITEMS -> config.items(query).size() - listRows();
			default -> 0;
		};
		int next = Math.clamp(scroll - (int) Math.signum(vertical), 0, Math.max(0, hidden));
		if (next == scroll) return false;
		scroll = next;
		if (page == Page.MINE) rebuildWidgets();
		if (page == Page.ITEMS) listItems();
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

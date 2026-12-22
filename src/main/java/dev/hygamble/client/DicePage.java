package dev.hygamble.client;

import dev.hygamble.core.DiceKind;
import dev.hygamble.core.DiceLog;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Coins won and lost with real Archfiend Dice. */
final class DicePage extends MenuPage {
	private static final int LINE = 12;
	/** Starting over needs a second click. */
	private boolean sure;

	DicePage(CasinoScreen menu) {
		super(menu);
	}

	@Override
	void init() {
		if (total().rolls() == 0) return;
		menu.button(width / 2 - 60, height - 48, 120, sure ? "Sure?" : "Start over", sure, b -> {
			if (sure) {
				config.diceLogs.clear();
				HygambleClient.markDirty();
			}
			sure = !sure;
			menu.refresh();
		}).help(sure ? "Click again to set all of these numbers back to zero." : "Sets these numbers back to zero. You are asked once more.");
	}

	private DiceLog log(DiceKind kind) {
		return config.diceLogs.getOrDefault(kind, new DiceLog());
	}

	private DiceLog total() {
		DiceLog total = new DiceLog();
		for (DiceKind kind : DiceKind.values()) total.add(log(kind));
		return total;
	}

	@Override
	void extract(GuiGraphicsExtractor graphics) {
		if (total().rolls() == 0) {
			graphics.centeredText(font, "No rolls yet.", width / 2, CONTENT + 34, 0xFFFFFFFF);
			graphics.centeredText(font, "Roll a real Archfiend Dice and", width / 2, CONTENT + 50, 0xFFAAAAAA);
			graphics.centeredText(font, "your profit is counted here.", width / 2, CONTENT + 60, 0xFFAAAAAA);
			return;
		}
		List<DiceLog> logs = List.of(log(DiceKind.ARCHFIEND), log(DiceKind.HIGH_CLASS), total());
		int y = CONTENT;
		row(graphics, y, "", List.of("Archfiend", "High Class", "Both"), 0xFF000000 | config.theme.text);
		graphics.fill(left + 9, y + 10, right - 9, y + 11, menu.line());
		y += LINE + 2;
		y = line(graphics, y, "Rolls", logs, l -> String.format("%,d", l.rolls()));
		y = line(graphics, y, "Paid to roll", logs, l -> DiceKind.coins(-l.spent));
		y = line(graphics, y, "Dice used up", logs, l -> l.usedUp() > 0 && l.pricedDice == 0 ? "?" : DiceKind.coins(-l.diceCost));
		y = line(graphics, y, "Won", logs, l -> DiceKind.coins(l.won));
		for (int i = 0; i < logs.size(); i++) {
			money(graphics, y, i, logs.get(i).profit());
			money(graphics, y + LINE, i, logs.get(i).average());
		}
		graphics.text(font, "Profit", left + 9, y, 0xFFFFFFFF);
		graphics.text(font, "Average per roll", left + 9, y + LINE, 0xFFFFFFFF);
		y += LINE * 2;
		y = line(graphics, y, "Sixes", logs, l -> l.rolls() == 0 ? "0"
				: String.format("%,d (%.0f%%)", l.faces[5], l.faces[5] * 100.0 / l.rolls()));
		// Each kind has its own streak, so there is none for both.
		line(graphics, y, "Rolls since last 6", logs, l -> l == logs.getLast() ? "" : String.format("%,d", l.sinceSix));
	}

	private int line(GuiGraphicsExtractor graphics, int y, String label, List<DiceLog> logs, Function<DiceLog, String> value) {
		row(graphics, y, label, logs.stream().map(value).toList(), 0xFFCCCCCC);
		return y + LINE;
	}

	private void row(GuiGraphicsExtractor graphics, int y, String label, List<String> values, int color) {
		graphics.text(font, label, left + 9, y, 0xFFFFFFFF);
		for (int i = 0; i < values.size(); i++) value(graphics, y, i, values.get(i), color);
	}

	private void money(GuiGraphicsExtractor graphics, int y, int column, long amount) {
		value(graphics, y, column, DiceKind.coins(amount), amount > 0 ? 0xFF55FF55 : amount < 0 ? 0xFFFF5555 : 0xFFCCCCCC);
	}

	/** Right-aligned, so that amounts can be compared. */
	private void value(GuiGraphicsExtractor graphics, int y, int column, String text, int color) {
		int columnWidth = (right - left - 118) / 3;
		int end = left + 109 + (column + 1) * columnWidth;
		int size = Math.min(font.width(text), columnWidth - 4);
		fitted(graphics, font, text, end - size, y, size, color);
	}

	@Override
	String help(int mouseX, int mouseY) {
		int unpriced = total().unpriced();
		if (unpriced > 0) return "The price of " + unpriced + " used up dice or dyes is not known yet, so it is missing in the profit.";
		boolean exact = config.diceLogs.keySet().stream().allMatch(config.rollCosts::containsKey);
		return "Dice count with their average lowest BIN of that day. " + (exact ? "The cost of a roll was measured with your purse."
				: "A roll counts as 666,666 or 6,666,666 until measured.");
	}
}

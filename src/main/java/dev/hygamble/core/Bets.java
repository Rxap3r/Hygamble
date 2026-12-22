package dev.hygamble.core;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bets as players write them: "250k", "1.5m", "20,000" or "all". */
public final class Bets {
	private static final Pattern AMOUNT = Pattern.compile("(\\d+(?:[.,]\\d+)*)([kmb]?)");
	private static final long LARGEST = 1_000_000_000_000_000L;
	/** The buttons go through 1, 2.5 and 5 times every power of ten. */
	private static final double[] STEPS = {1, 2.5, 5};

	private Bets() {
	}

	/** @return the amount, or -1 if the text makes no sense or is below the smallest bet */
	public static long parse(String text, long balance) {
		String typed = text.toLowerCase(Locale.ROOT).replaceAll("[\\s'’_]", "");
		if (typed.equals("all")) return balance >= Config.MIN_BET ? balance : -1;
		Matcher m = AMOUNT.matcher(typed);
		if (!m.matches()) return -1;
		String number = m.group(1);
		// A single dot or comma is a decimal sign, unless exactly three digits follow a number without a letter.
		boolean decimal = number.matches("\\d+[.,]\\d+") && !(m.group(2).isEmpty() && number.matches("\\d+[.,]\\d{3}"));
		number = decimal ? number.replace(',', '.') : number.replaceAll("[.,]", "");
		BigDecimal value = new BigDecimal(number).scaleByPowerOfTen(switch (m.group(2)) {
			case "k" -> 3;
			case "m" -> 6;
			case "b" -> 9;
			default -> 0;
		});
		if (value.compareTo(BigDecimal.valueOf(LARGEST)) > 0) return LARGEST;
		return value.longValue() < Config.MIN_BET ? -1 : value.longValue();
	}

	/** Short where that is exact, such as "2.5M", otherwise in full. */
	public static String format(long amount) {
		String[] units = {"B", "M", "K"};
		long unit = 1_000_000_000;
		for (String name : units) {
			if (amount >= unit && amount % (unit / 100) == 0) {
				return BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(unit)).stripTrailingZeros().toPlainString() + name;
			}
			unit /= 1000;
		}
		return String.format(Locale.ROOT, "%,d", amount);
	}

	/** The next larger or smaller round bet, within what the player has. */
	public static long step(long bet, boolean up, long balance) {
		long best = up ? balance : Config.MIN_BET;
		for (long power = Config.MIN_BET; power <= LARGEST / 10; power *= 10) {
			for (double step : STEPS) {
				long round = (long) (power * step);
				if (up ? round > bet && round < best : round < bet && round > best && round <= balance) best = round;
			}
		}
		return Math.max(Config.MIN_BET, best);
	}
}

package dev.hygamble.core;

import java.util.function.ObjLongConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds out what a roll of the dice really costs. Their description only says "666.7k", but the purse on the
 * scoreboard falls by the exact amount. Two rolls have to agree, as other coins can come in at the same moment.
 */
public final class PurseMeter {
	private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy): ([\\d,]+)");
	/** Scoreboard and chat message do not arrive together. */
	private static final long CLOSE_MILLIS = 3000;

	private final ObjLongConsumer<DiceKind> found;
	private long purse = -1;
	private long fall;
	private long fallAt;
	private DiceKind rolled;
	private long rolledAt;
	private DiceKind lastKind;
	private long lastCost;

	/** @param found called with the cost of one roll */
	public PurseMeter(ObjLongConsumer<DiceKind> found) {
		this.found = found;
	}

	/** Coins in a line of the scoreboard, or -1 if it is about something else. */
	public static long read(String line) {
		Matcher m = PURSE.matcher(line);
		if (!m.find()) return -1;
		try {
			return Long.parseLong(m.group(1).replace(",", ""));
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	public void purse(long coins, long now) {
		if (coins == purse) return;
		if (purse > coins) {
			fall = purse - coins;
			fallAt = now;
		}
		purse = coins;
		match(now);
	}

	public void rolled(DiceKind kind, long now) {
		rolled = kind;
		rolledAt = now;
		match(now);
	}

	/** Forgets everything, as the purse of another profile has nothing to do with this one. */
	public void reset() {
		purse = -1;
		fall = 0;
		rolled = null;
	}

	private void match(long now) {
		if (rolled == null || fall == 0 || now - rolledAt > CLOSE_MILLIS || now - fallAt > CLOSE_MILLIS || !rolled.fits(fall)) return;
		if (rolled == lastKind && fall == lastCost) found.accept(rolled, fall);
		lastKind = rolled;
		lastCost = fall;
		rolled = null;
		fall = 0;
	}
}

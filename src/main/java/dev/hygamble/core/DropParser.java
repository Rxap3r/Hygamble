package dev.hygamble.core;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recognises SkyBlock drop messages. Every pattern is anchored to the start of the line, so another
 * player typing "RARE DROP!" in chat (which arrives with a name in front) never matches.
 */
public final class DropParser {
	/** Drop prefixes from most common to rarest; the index is the tier. */
	public static final List<String> TIERS =
			List.of("RARE", "VERY RARE", "CRAZY RARE", "INSANE", "PRAY TO RNGESUS");
	private static final int[] TIER_COLORS = {0xFFAA00, 0x5555FF, 0xFF55FF, 0xFF5555, 0xAA0000};

	private static final Pattern FORMATTING = Pattern.compile("(?i)§[0-9A-FK-ORX]");
	private static final Pattern DROP = Pattern.compile(
			"^(PRAY TO RNGESUS|INSANE|CRAZY RARE|VERY RARE|RARE|PET) DROP!\\s+(.+)$");
	private static final Pattern MAGIC_FIND = Pattern.compile("\\s*\\(\\+[\\d,.]+%?\\s*✯[^)]*\\)!?\\s*$");
	private static final Pattern DUG_OUT = Pattern.compile("^You dug out (?:an? )?(.+?)!?$");
	private static final Pattern DYE = Pattern.compile(
			"^WOW! (?:\\[[^\\]]+] )?(\\w{1,16}) found (?:an? )?(.+? Dye)\\b.*$");
	private static final Pattern DICE = Pattern.compile(
			"^Your ((?:High Class )?Archfiend Dice) rolled an? ([1-7])!.*$");
	private static final Pattern CATCH = Pattern.compile(
			"^(?:\\W\\s*)?(GOOD|GREAT|OUTSTANDING) CATCH! You caught (?:an? )?(.+?)!?$");
	private static final Pattern CROP = Pattern.compile("^RARE CROP!\\s+(.+?)(?:\\s+\\(.*\\))?$");

	/** Words that hint at a drop in a line no pattern knows. */
	private static final Pattern HINT = Pattern.compile(
			"DROP|CATCH|CROP!|RARE|JACKPOT|WOW!|TROPHY|\\bPET\\b|✯|\\bDye\\b|Archfiend|(?i:magic find|dug out|you (?:found|caught|obtained))");
	/** Chat of other players, private messages and party, guild or island chat. */
	private static final Pattern PLAYER_CHAT = Pattern.compile(
			"^(?:(?:Party|Guild|Officer|Co-op|Friend) > .*|(?:From|To) .*|[^:]{0,40}?\\w{1,16}(?: \\[[^\\]]+])?: .*)$");
	/** Announcements about somebody, such as "[MVP+] Name has obtained ...". */
	private static final Pattern ABOUT_PLAYER = Pattern.compile(
			"^(?:WOW! )?(?:\\[[^\\]]+] )*(\\w{1,16}) (?:has |just )?(?:found|obtained|caught|received|unlocked|got|dropped|rolled)\\b.*$");
	private static final int MAX_LINE = 200;

	private DropParser() {
	}

	public static String clean(String raw) {
		return FORMATTING.matcher(raw).replaceAll("").strip();
	}

	public static Optional<DropEvent> parse(String raw, String ownName, List<Trigger> triggers) {
		String line = clean(raw);
		Matcher m;

		if ((m = DROP.matcher(line)).matches()) {
			String item = itemName(m.group(2));
			if (item.endsWith(" Dye")) return Optional.of(dye(item));
			if (m.group(1).equals("PET")) {
				return Optional.of(new DropEvent(DropEvent.Kind.PET, item, 0xFFAA00, 0, 0));
			}
			int tier = TIERS.indexOf(m.group(1));
			return Optional.of(new DropEvent(DropEvent.Kind.DROP, item, TIER_COLORS[tier], tier, 0));
		}

		if ((m = DYE.matcher(line)).matches()) {
			// The whole lobby sees this broadcast; only your own dye gets a spin.
			return m.group(1).equalsIgnoreCase(ownName) ? Optional.of(dye(m.group(2))) : Optional.empty();
		}

		if ((m = DICE.matcher(line)).matches()) {
			int face = Integer.parseInt(m.group(2));
			return Optional.of(new DropEvent(DropEvent.Kind.DICE, m.group(1), DiceGame.faceColor(face), 0, face));
		}

		if ((m = CATCH.matcher(line)).matches()) {
			int color = switch (m.group(1).toUpperCase(Locale.ROOT)) {
				case "OUTSTANDING" -> 0xFFAA00;
				case "GREAT" -> 0xAA00AA;
				default -> 0x55FFFF;
			};
			return Optional.of(new DropEvent(DropEvent.Kind.CATCH, m.group(2), color, 0, 0));
		}

		if ((m = CROP.matcher(line)).matches()) {
			return Optional.of(new DropEvent(DropEvent.Kind.CROP, m.group(1), 0x55FF55, 0, 0));
		}

		for (Trigger trigger : triggers) {
			m = trigger.pattern().matcher(line);
			if (m.find()) {
				String item = m.groupCount() > 0 && m.group(1) != null ? m.group(1) : trigger.label();
				return Optional.of(new DropEvent(DropEvent.Kind.TRIGGER, item, trigger.color(), trigger.slots() ? 2 : 1, 0));
			}
		}

		return Optional.empty();
	}

	/**
	 * For a line {@link #parse} does not know: the text to keep if it looks like a drop of this player. Lines by or
	 * about other players are left out, and the own name is replaced, so the result can be passed on.
	 */
	public static Optional<String> unrecognised(String raw, String ownName) {
		String line = clean(raw).replaceAll("\\s*\\R\\s*", " | ");
		if (!HINT.matcher(line).find() || PLAYER_CHAT.matcher(line).matches()) return Optional.empty();
		Matcher about = ABOUT_PLAYER.matcher(line);
		if (about.matches() && !about.group(1).equalsIgnoreCase(ownName) && !about.group(1).equalsIgnoreCase("You")) {
			return Optional.empty();
		}
		if (!ownName.isEmpty()) line = line.replaceAll("(?i)\\b" + Pattern.quote(ownName) + "\\b", "<me>");
		return Optional.of(line.length() > MAX_LINE ? line.substring(0, MAX_LINE) + "..." : line);
	}

	private static DropEvent dye(String name) {
		return new DropEvent(DropEvent.Kind.DYE, name, Catalog.dyeColor(name), 0, 0);
	}

	private static String itemName(String text) {
		String item = MAGIC_FIND.matcher(text).replaceFirst("").strip();
		Matcher dug = DUG_OUT.matcher(item);
		if (dug.matches()) item = dug.group(1);
		// Slayer drops are wrapped: "(Revenant Viscera)".
		if (item.startsWith("(") && item.endsWith(")")) item = item.substring(1, item.length() - 1).strip();
		return item;
	}

	/** A user-defined chat pattern. Capture group 1, if present, is the item name. */
	public record Trigger(Pattern pattern, String label, int color, boolean slots) {
	}
}

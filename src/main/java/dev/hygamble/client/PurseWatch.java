package dev.hygamble.client;

import dev.hygamble.core.DropParser;
import dev.hygamble.core.PurseMeter;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** Reads the purse from the scoreboard on the right of the screen. */
final class PurseWatch {
	private PurseWatch() {
	}

	/** Coins in the purse, or -1 if they are not shown. */
	static long read(ClientLevel level) {
		if (level == null) return -1;
		Scoreboard scoreboard = level.getScoreboard();
		Objective sidebar = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (sidebar == null) return -1;
		for (PlayerScoreEntry entry : scoreboard.listPlayerScores(sidebar)) {
			// Hypixel puts the text into the team around an invisible name.
			PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
			String line = team == null ? entry.owner() : team.getPlayerPrefix().getString() + team.getPlayerSuffix().getString();
			long coins = PurseMeter.read(DropParser.clean(line));
			if (coins >= 0) return coins;
		}
		return -1;
	}
}

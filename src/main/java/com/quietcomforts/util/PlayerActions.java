package com.quietcomforts.util;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/**
 * Tracks whether the server is currently handling a player's action (using or placing an item, interacting with an
 * entity, clicking in a menu). Features use it to tell player-caused changes apart from everything else. Actions are
 * handled one at a time on the server thread, so a simple counter is enough.
 */
public final class PlayerActions {
	private static int depth;

	private PlayerActions() {
	}

	public static void init() {
		// Safety net: an action that threw an exception never reached exit().
		ServerTickEvents.END_SERVER_TICK.register(server -> depth = 0);
	}

	public static void enter() {
		depth++;
	}

	public static void exit() {
		depth = Math.max(0, depth - 1);
	}

	public static boolean inProgress() {
		return depth > 0;
	}
}

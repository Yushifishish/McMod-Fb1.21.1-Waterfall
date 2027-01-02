package com.yushifishish.waterfall.client.skin;

import java.util.UUID;

/**
 * Limits the per-player skin override to first-person hand rendering. Any
 * other getSkin() call (including our own source-texture lookup) therefore
 * keeps seeing the original player skin.
 */
public final class HandRenderContext {
	private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);
	private static final ThreadLocal<UUID> PLAYER = new ThreadLocal<>();

	private HandRenderContext() {
	}

	public static void enter(UUID player) {
		DEPTH.set(DEPTH.get() + 1);
		PLAYER.set(player);
	}

	public static void exit() {
		int next = DEPTH.get() - 1;
		if (next <= 0) {
			DEPTH.remove();
			PLAYER.remove();
		} else {
			DEPTH.set(next);
		}
	}

	public static UUID player() {
		return DEPTH.get() > 0 ? PLAYER.get() : null;
	}
}

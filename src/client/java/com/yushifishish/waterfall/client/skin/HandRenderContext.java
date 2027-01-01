package com.yushifishish.waterfall.client.skin;

/**
 * Limits the per-player skin override to first-person hand rendering. Any
 * other getSkin() call (including our own source-texture lookup) therefore
 * keeps seeing the original player skin.
 */
public final class HandRenderContext {
	private static final ThreadLocal<Integer> DEPTH = ThreadLocal.withInitial(() -> 0);

	private HandRenderContext() {
	}

	public static void enter() {
		DEPTH.set(DEPTH.get() + 1);
	}

	public static void exit() {
		int next = DEPTH.get() - 1;
		if (next <= 0) {
			DEPTH.remove();
		} else {
			DEPTH.set(next);
		}
	}

	public static boolean active() {
		return DEPTH.get() > 0;
	}
}


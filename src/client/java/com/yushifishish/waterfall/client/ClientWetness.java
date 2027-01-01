package com.yushifishish.waterfall.client;

import com.yushifishish.waterfall.body.BodyPart;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientWetness {
	private static final Map<UUID, byte[]> LEVELS = new HashMap<>();

	private ClientWetness() {
	}

	public static void put(UUID player, byte[] levels) {
		if (levels == null || levels.length != BodyPart.COUNT) {
			return;
		}
		LEVELS.put(player, levels.clone());
	}

	public static byte[] get(UUID player) {
		return LEVELS.get(player);
	}

	public static int[] percentages(UUID player) {
		int[] result = new int[BodyPart.COUNT];
		byte[] levels = LEVELS.get(player);
		if (levels == null) {
			return result;
		}
		for (int i = 0; i < result.length; i++) {
			result[i] = Math.round((levels[i] & 0xFF) * 100.0F / 255.0F);
		}
		return result;
	}

	public static int maxLevel(UUID player) {
		byte[] levels = LEVELS.get(player);
		if (levels == null) {
			return 0;
		}
		int max = 0;
		for (byte level : levels) {
			max = Math.max(max, level & 0xFF);
		}
		return max;
	}

	public static void clear() {
		LEVELS.clear();
	}
}


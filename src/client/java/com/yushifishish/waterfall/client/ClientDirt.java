package com.yushifishish.waterfall.client;

import com.yushifishish.waterfall.body.BodyPart;
import com.yushifishish.waterfall.material.StainKind;
import com.yushifishish.waterfall.network.DirtSyncPayload;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientDirt {
	private static final Map<UUID, byte[]> LEVELS = new HashMap<>();

	private ClientDirt() {
	}

	public static void put(UUID player, byte[] levels) {
		if (levels == null || levels.length != DirtSyncPayload.LEVEL_COUNT) {
			return;
		}
		LEVELS.put(player, levels.clone());
	}

	public static byte[] get(UUID player) {
		return LEVELS.get(player);
	}

	public static int[] maxPercentages(UUID player) {
		int[] result = new int[StainKind.COUNT];
		byte[] levels = LEVELS.get(player);
		if (levels == null) {
			return result;
		}
		for (BodyPart part : BodyPart.values()) {
			for (StainKind kind : StainKind.values()) {
				int value = levels[kind.indexFor(part)] & 0xFF;
				result[kind.index()] = Math.max(result[kind.index()],
						Math.round(value * 100.0F / 255.0F));
			}
		}
		return result;
	}

	public static void clear() {
		LEVELS.clear();
	}
}


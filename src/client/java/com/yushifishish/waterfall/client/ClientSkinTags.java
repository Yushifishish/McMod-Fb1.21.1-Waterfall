package com.yushifishish.waterfall.client;

import com.yushifishish.waterfall.material.SkinTagLimits;
import com.yushifishish.waterfall.network.SkinTagsC2SPayload;
import com.yushifishish.waterfall.network.SkinTagsS2CPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ClientSkinTags {
	public enum SaveResult {
		OK,
		TOO_MANY,
		NO_SERVER,
		INVALID
	}

	public record TagData(int width, int height, int skinHash, Map<Integer, Byte> overrides) {
		public TagData(int width, int height, int skinHash, Map<Integer, Byte> overrides) {
			this.width = width;
			this.height = height;
			this.skinHash = skinHash;
			this.overrides = Collections.unmodifiableMap(new LinkedHashMap<>(overrides));
		}
	}

	private static final class Pending {
		final int width;
		final int height;
		final int skinHash;
		final int total;
		final Map<Integer, Byte> overrides = new HashMap<>();
		int received;

		Pending(int width, int height, int skinHash, int total) {
			this.width = width;
			this.height = height;
			this.skinHash = skinHash;
			this.total = total;
		}
	}

	private static final Map<UUID, TagData> TAGS = new HashMap<>();
	private static final Map<UUID, Integer> VERSIONS = new HashMap<>();
	private static final Map<UUID, Pending> PENDING = new HashMap<>();

	private ClientSkinTags() {
	}

	public static void receive(SkinTagsS2CPayload payload) {
		UUID owner = payload.player();
		if (owner == null || payload.total() < 1 || payload.total() > SkinTagLimits.MAX_CHUNKS
				|| payload.index() < 0 || payload.index() >= payload.total()
				|| payload.pixels().length != payload.roles().length
				|| payload.pixels().length > SkinTagLimits.CHUNK_SIZE) {
			return;
		}
		if (payload.reset()) {
			boolean empty = payload.width() == 0 && payload.height() == 0;
			boolean valid = empty
					? payload.total() == 1 && payload.pixels().length == 0
					: payload.width() > 0 && payload.width() <= SkinTagLimits.MAX_DIMENSION
					&& payload.height() > 0 && payload.height() <= SkinTagLimits.MAX_DIMENSION;
			if (!valid) {
				PENDING.remove(owner);
				return;
			}
			PENDING.put(owner, new Pending(payload.width(), payload.height(), payload.skinHash(), payload.total()));
		}
		Pending current = PENDING.get(owner);
		if (current == null || payload.index() != current.received
				|| payload.width() != current.width
				|| payload.height() != current.height
				|| payload.total() != current.total
				|| payload.skinHash() != current.skinHash) {
			PENDING.remove(owner);
			return;
		}
		long cells = (long) current.width * current.height;
		for (int i = 0; i < payload.pixels().length; i++) {
			int index = payload.pixels()[i];
			int role = payload.roles()[i];
			if (index < 0 || (long) index >= cells || role < 1 || role > 4) {
				PENDING.remove(owner);
				return;
			}
			current.overrides.put(index, (byte) role);
			if (current.overrides.size() > SkinTagLimits.MAX_ENTRIES) {
				PENDING.remove(owner);
				return;
			}
		}
		current.received++;
		if (current.received == current.total) {
			TagData data = current.width == 0
					? new TagData(0, 0, 0, Collections.emptyMap())
					: new TagData(current.width, current.height, current.skinHash, current.overrides);
			TAGS.put(owner, data);
			VERSIONS.merge(owner, 1, Integer::sum);
			PENDING.remove(owner);
		}
	}

	public static TagData get(UUID player) {
		return TAGS.get(player);
	}

	public static int version(UUID player) {
		return VERSIONS.getOrDefault(player, 0);
	}

	public static SaveResult save(byte[] overrides, int width, int height, int skinHash) {
		if (width < 1 || height < 1 || width > SkinTagLimits.MAX_DIMENSION
				|| height > SkinTagLimits.MAX_DIMENSION
				|| overrides == null || (long) width * height != overrides.length) {
			return SaveResult.INVALID;
		}
		int count = 0;
		for (byte role : overrides) {
			if (role != 0) {
				if (role < 1 || role > 4) {
					return SaveResult.INVALID;
				}
				count++;
			}
		}
		if (count > SkinTagLimits.MAX_ENTRIES) {
			return SaveResult.TOO_MANY;
		}
		if (!ClientPlayNetworking.canSend(SkinTagsC2SPayload.TYPE)) {
			return SaveResult.NO_SERVER;
		}
		int[] pixels = new int[count];
		byte[] roles = new byte[count];
		int at = 0;
		for (int index = 0; index < overrides.length; index++) {
			if (overrides[index] != 0) {
				pixels[at] = index;
				roles[at] = overrides[index];
				at++;
			}
		}
		int chunks = Math.max(1, (count + SkinTagLimits.CHUNK_SIZE - 1) / SkinTagLimits.CHUNK_SIZE);
		if (chunks > SkinTagLimits.MAX_CHUNKS) {
			return SaveResult.TOO_MANY;
		}
		for (int chunk = 0; chunk < chunks; chunk++) {
			int from = chunk * SkinTagLimits.CHUNK_SIZE;
			int to = Math.min(count, from + SkinTagLimits.CHUNK_SIZE);
			int[] chunkPixels = new int[to - from];
			byte[] chunkRoles = new byte[to - from];
			System.arraycopy(pixels, from, chunkPixels, 0, chunkPixels.length);
			System.arraycopy(roles, from, chunkRoles, 0, chunkRoles.length);
			ClientPlayNetworking.send(new SkinTagsC2SPayload(width, height, skinHash,
					chunk == 0, chunk, chunks, chunkPixels, chunkRoles));
		}
		return SaveResult.OK;
	}

	public static void clear() {
		TAGS.clear();
		VERSIONS.clear();
		PENDING.clear();
	}
}

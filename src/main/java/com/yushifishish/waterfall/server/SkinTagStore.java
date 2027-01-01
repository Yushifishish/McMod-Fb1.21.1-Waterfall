package com.yushifishish.waterfall.server;

import com.google.gson.reflect.TypeToken;
import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.material.SkinTagLimits;
import com.yushifishish.waterfall.network.SkinTagsC2SPayload;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;

import java.io.Reader;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class SkinTagStore {
	public record TagSet(int width, int height, int skinHash, Map<Integer, Byte> pixels) {
		public TagSet(int width, int height, int skinHash, Map<Integer, Byte> pixels) {
			this.width = width;
			this.height = height;
			this.skinHash = skinHash;
			this.pixels = Collections.unmodifiableMap(new LinkedHashMap<>(pixels));
		}
	}

	public enum Result {
		PARTIAL,
		COMPLETE,
		INVALID
	}

	private static final class Pending {
		final int width;
		final int height;
		final int skinHash;
		final int total;
		final Map<Integer, Byte> pixels = new HashMap<>();
		int received;

		Pending(int width, int height, int skinHash, int total) {
			this.width = width;
			this.height = height;
			this.skinHash = skinHash;
			this.total = total;
		}
	}

	private static final class DiskFile {
		int version = 1;
		Map<String, DiskTags> players = new LinkedHashMap<>();
	}

	private static final class DiskTags {
		int width;
		int height;
		int skinHash;
		Map<String, Integer> pixels = new LinkedHashMap<>();
	}

	private final Path path;
	private final Map<UUID, TagSet> tags = new LinkedHashMap<>();
	private final Map<UUID, Pending> pending = new HashMap<>();

	public SkinTagStore() {
		this.path = FabricLoader.getInstance().getConfigDir().resolve("waterfall").resolve("skin-tags.json");
	}

	public void load() {
		this.tags.clear();
		this.pending.clear();
		if (!Files.exists(this.path)) {
			return;
		}
		try (Reader reader = Files.newBufferedReader(this.path, StandardCharsets.UTF_8)) {
			Type type = new TypeToken<DiskFile>() {
			}.getType();
			DiskFile file = Waterfall.GSON.fromJson(reader, type);
			if (file == null || file.players == null) {
				return;
			}
			for (Map.Entry<String, DiskTags> entry : file.players.entrySet()) {
				try {
					UUID uuid = UUID.fromString(entry.getKey());
					TagSet tagSet = fromDisk(entry.getValue());
					if (tagSet != null) {
						this.tags.put(uuid, tagSet);
					}
				} catch (RuntimeException exception) {
					Waterfall.LOGGER.warn("Skipping invalid skin tags for {}", entry.getKey(), exception);
				}
			}
		} catch (Exception exception) {
			Waterfall.LOGGER.warn("Could not read {}", this.path, exception);
		}
	}

	private static TagSet fromDisk(DiskTags disk) {
		if (disk == null || disk.width < 1 || disk.width > SkinTagLimits.MAX_DIMENSION
				|| disk.height < 1 || disk.height > SkinTagLimits.MAX_DIMENSION
				|| disk.pixels == null || disk.pixels.size() > SkinTagLimits.MAX_ENTRIES) {
			return null;
		}
		Map<Integer, Byte> pixels = new HashMap<>();
		for (Map.Entry<String, Integer> entry : disk.pixels.entrySet()) {
			int index;
			try {
				index = Integer.parseInt(entry.getKey());
			} catch (NumberFormatException exception) {
				return null;
			}
			int role = entry.getValue() == null ? 0 : entry.getValue();
			long cells = (long) disk.width * disk.height;
			if (index < 0 || (long) index >= cells || role < 1 || role > 4) {
				return null;
			}
			pixels.put(index, (byte) role);
		}
		return new TagSet(disk.width, disk.height, disk.skinHash, pixels);
	}

	public void save() {
		DiskFile file = new DiskFile();
		for (Map.Entry<UUID, TagSet> entry : this.tags.entrySet()) {
			TagSet set = entry.getValue();
			DiskTags disk = new DiskTags();
			disk.width = set.width();
			disk.height = set.height();
			disk.skinHash = set.skinHash();
			for (Map.Entry<Integer, Byte> pixel : new TreeMap<>(set.pixels()).entrySet()) {
				disk.pixels.put(Integer.toString(pixel.getKey()), (int) pixel.getValue());
			}
			file.players.put(entry.getKey().toString(), disk);
		}
		try {
			Files.createDirectories(this.path.getParent());
			Path temp = this.path.resolveSibling(this.path.getFileName() + ".tmp");
			Files.writeString(temp, Waterfall.GSON.toJson(file), StandardCharsets.UTF_8);
			try {
				Files.move(temp, this.path, StandardCopyOption.REPLACE_EXISTING,
						StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temp, this.path, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception exception) {
			Waterfall.LOGGER.warn("Could not save {}", this.path, exception);
		}
	}

	public Result accept(ServerPlayer player, SkinTagsC2SPayload payload) {
		UUID uuid = player.getUUID();
		if (payload.total() < 1 || payload.total() > SkinTagLimits.MAX_CHUNKS
				|| payload.index() < 0 || payload.index() >= payload.total()
				|| payload.pixels().length != payload.roles().length
				|| payload.pixels().length > SkinTagLimits.CHUNK_SIZE) {
			return this.invalid(uuid);
		}
		if (payload.reset()) {
			if (payload.index() != 0
					|| payload.width() < 1 || payload.width() > SkinTagLimits.MAX_DIMENSION
					|| payload.height() < 1 || payload.height() > SkinTagLimits.MAX_DIMENSION) {
				return this.invalid(uuid);
			}
			this.pending.put(uuid, new Pending(payload.width(), payload.height(), payload.skinHash(), payload.total()));
		}
		Pending current = this.pending.get(uuid);
		if (current == null || payload.index() != current.received
				|| payload.width() != current.width
				|| payload.height() != current.height
				|| payload.total() != current.total
				|| payload.skinHash() != current.skinHash) {
			return this.invalid(uuid);
		}
		long cells = (long) current.width * current.height;
		for (int i = 0; i < payload.pixels().length; i++) {
			int index = payload.pixels()[i];
			int role = payload.roles()[i];
			if (index < 0 || (long) index >= cells || role < 1 || role > 4) {
				return this.invalid(uuid);
			}
			current.pixels.put(index, (byte) role);
			if (current.pixels.size() > SkinTagLimits.MAX_ENTRIES) {
				return this.invalid(uuid);
			}
		}
		current.received++;
		if (current.received == current.total) {
			TagSet set = new TagSet(current.width, current.height, current.skinHash, current.pixels);
			this.tags.put(uuid, set);
			this.pending.remove(uuid);
			this.save();
			return Result.COMPLETE;
		}
		return Result.PARTIAL;
	}

	private Result invalid(UUID uuid) {
		this.pending.remove(uuid);
		return Result.INVALID;
	}

	public TagSet tagSet(UUID uuid) {
		return this.tags.get(uuid);
	}

	public List<UUID> owners() {
		return new ArrayList<>(this.tags.keySet());
	}

	public void forgetPending(UUID uuid) {
		this.pending.remove(uuid);
	}
}

package com.yushifishish.waterfall.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.yushifishish.waterfall.Waterfall;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WaterfallClientConfig {
	public static final int CLOTHES_MAX = 70;
	public static final int HAIR_MAX = 60;
	public static final int SKIN_MAX = 40;
	public static final int DEFAULT_CLOTHES = 45;
	public static final int DEFAULT_HAIR = 30;
	public static final int DEFAULT_SKIN = 10;
	public static final int DEFAULT_CLOTHES_FLESH_BLEND = 92;
	public static final int CLOTHES_FLESH_BLEND_MAX = 100;

	public static boolean enabled = true;
	public static int clothesDarkeningPercent = DEFAULT_CLOTHES;
	public static int hairDarkeningPercent = DEFAULT_HAIR;
	public static int skinDarkeningPercent = DEFAULT_SKIN;
	public static int clothesFleshBlendPercent = DEFAULT_CLOTHES_FLESH_BLEND;
	public static boolean droplets = true;
	public static boolean particles = true;

	private static int version;

	private WaterfallClientConfig() {
	}

	public static void load() {
		enabled = true;
		clothesDarkeningPercent = DEFAULT_CLOTHES;
		hairDarkeningPercent = DEFAULT_HAIR;
		skinDarkeningPercent = DEFAULT_SKIN;
		clothesFleshBlendPercent = DEFAULT_CLOTHES_FLESH_BLEND;
		droplets = true;
		particles = true;
		Path path = path();
		boolean migrateConfig = false;
		try {
			Files.createDirectories(path.getParent());
			if (!Files.exists(path)) {
				save();
				return;
			}
			String text = Files.readString(path, StandardCharsets.UTF_8);
			JsonElement parsed = com.google.gson.JsonParser.parseString(text);
			if (parsed.isJsonObject()) {
				JsonObject object = parsed.getAsJsonObject();
				enabled = readBoolean(object, "enabled", true);
				clothesDarkeningPercent = readInt(object, "clothesDarkeningPercent",
						DEFAULT_CLOTHES, 0, CLOTHES_MAX);
				hairDarkeningPercent = readInt(object, "hairDarkeningPercent",
						DEFAULT_HAIR, 0, HAIR_MAX);
				skinDarkeningPercent = readInt(object, "skinDarkeningPercent",
						DEFAULT_SKIN, 0, SKIN_MAX);
				if (!object.has("clothesFleshBlendPercent")) {
					migrateConfig = true;
				}
				clothesFleshBlendPercent = readInt(object, "clothesFleshBlendPercent",
						DEFAULT_CLOTHES_FLESH_BLEND, 0, CLOTHES_FLESH_BLEND_MAX);
				droplets = readBoolean(object, "droplets", true);
				particles = readBoolean(object, "particles", true);
			}
		} catch (Exception exception) {
			Waterfall.LOGGER.warn("Could not read client config", exception);
		}
		version++;
		if (migrateConfig) {
			save();
		}
	}

	public static void save() {
		Path path = path();
		JsonObject object = new JsonObject();
		object.addProperty("enabled", enabled);
		object.addProperty("clothesDarkeningPercent", clothesDarkeningPercent);
		object.addProperty("hairDarkeningPercent", hairDarkeningPercent);
		object.addProperty("skinDarkeningPercent", skinDarkeningPercent);
		object.addProperty("clothesFleshBlendPercent", clothesFleshBlendPercent);
		object.addProperty("droplets", droplets);
		object.addProperty("particles", particles);
		try {
			Files.createDirectories(path.getParent());
			Files.writeString(path, Waterfall.GSON.toJson(object), StandardCharsets.UTF_8);
		} catch (Exception exception) {
			Waterfall.LOGGER.warn("Could not save client config", exception);
		}
		version++;
	}

	public static int version() {
		return version;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("waterfall-client.json");
	}

	private static boolean readBoolean(JsonObject object, String key, boolean fallback) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}
		JsonPrimitive primitive = element.getAsJsonPrimitive();
		if (!primitive.isBoolean()) {
			return fallback;
		}
		return primitive.getAsBoolean();
	}

	private static int readInt(JsonObject object, String key, int fallback, int min, int max) {
		JsonElement element = object.get(key);
		if (element == null || !element.isJsonPrimitive()) {
			return fallback;
		}
		JsonPrimitive primitive = element.getAsJsonPrimitive();
		if (!primitive.isNumber()) {
			return fallback;
		}
		try {
			return Math.max(min, Math.min(max, primitive.getAsInt()));
		} catch (RuntimeException exception) {
			return fallback;
		}
	}
}

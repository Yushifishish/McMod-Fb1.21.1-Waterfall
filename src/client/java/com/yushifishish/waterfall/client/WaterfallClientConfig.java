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
	public static final int DEFAULT_CLOTHES_REVEAL = 60;
	public static final int DEFAULT_CLOTHES_DETAIL = 60;
	public static final int DEFAULT_CLOTHES_THICKNESS_BIAS = 60;
	public static final int DEFAULT_CLOTHES_SATURATION = 25;
	public static final int DEFAULT_CLOTHES_SHEEN = 15;
	public static final int CLOTHES_REVEAL_MAX = 100;
	public static final int CLOTHES_DETAIL_MAX = 100;
	public static final int CLOTHES_THICKNESS_BIAS_MAX = 100;
	public static final int CLOTHES_SATURATION_MAX = 100;
	public static final int CLOTHES_SHEEN_MAX = 100;

	public static boolean enabled = true;
	public static int clothesDarkeningPercent = DEFAULT_CLOTHES;
	public static int hairDarkeningPercent = DEFAULT_HAIR;
	public static int skinDarkeningPercent = DEFAULT_SKIN;
	public static int clothesRevealPercent = DEFAULT_CLOTHES_REVEAL;
	public static int clothesDetailPercent = DEFAULT_CLOTHES_DETAIL;
	public static int clothesThicknessBiasPercent = DEFAULT_CLOTHES_THICKNESS_BIAS;
	public static int clothesSaturationPercent = DEFAULT_CLOTHES_SATURATION;
	public static int clothesSheenPercent = DEFAULT_CLOTHES_SHEEN;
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
		clothesRevealPercent = DEFAULT_CLOTHES_REVEAL;
		clothesDetailPercent = DEFAULT_CLOTHES_DETAIL;
		clothesThicknessBiasPercent = DEFAULT_CLOTHES_THICKNESS_BIAS;
		clothesSaturationPercent = DEFAULT_CLOTHES_SATURATION;
		clothesSheenPercent = DEFAULT_CLOTHES_SHEEN;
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
				if (!object.has("clothesRevealPercent")
						|| !object.has("clothesDetailPercent")
						|| !object.has("clothesThicknessBiasPercent")
						|| !object.has("clothesSaturationPercent")
						|| !object.has("clothesSheenPercent")) {
					migrateConfig = true;
				}
				clothesRevealPercent = readInt(object, "clothesRevealPercent",
						DEFAULT_CLOTHES_REVEAL, 0, CLOTHES_REVEAL_MAX);
				clothesDetailPercent = readInt(object, "clothesDetailPercent",
						DEFAULT_CLOTHES_DETAIL, 0, CLOTHES_DETAIL_MAX);
				clothesThicknessBiasPercent = readInt(object, "clothesThicknessBiasPercent",
						DEFAULT_CLOTHES_THICKNESS_BIAS, 0, CLOTHES_THICKNESS_BIAS_MAX);
				clothesSaturationPercent = readInt(object, "clothesSaturationPercent",
						DEFAULT_CLOTHES_SATURATION, 0, CLOTHES_SATURATION_MAX);
				clothesSheenPercent = readInt(object, "clothesSheenPercent",
						DEFAULT_CLOTHES_SHEEN, 0, CLOTHES_SHEEN_MAX);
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
		object.addProperty("clothesRevealPercent", clothesRevealPercent);
		object.addProperty("clothesDetailPercent", clothesDetailPercent);
		object.addProperty("clothesThicknessBiasPercent", clothesThicknessBiasPercent);
		object.addProperty("clothesSaturationPercent", clothesSaturationPercent);
		object.addProperty("clothesSheenPercent", clothesSheenPercent);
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

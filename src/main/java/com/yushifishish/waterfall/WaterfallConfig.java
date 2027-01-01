package com.yushifishish.waterfall;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WaterfallConfig {
	public static final int DEFAULT_WET_IN_WATER_SECONDS = 3;
	public static final int DEFAULT_WET_IN_RAIN_SECONDS = 20;
	public static final int DEFAULT_DRY_IN_SUN_SECONDS = 90;

	private static int wetInWaterSeconds = DEFAULT_WET_IN_WATER_SECONDS;
	private static int wetInRainSeconds = DEFAULT_WET_IN_RAIN_SECONDS;
	private static int dryInSunSeconds = DEFAULT_DRY_IN_SUN_SECONDS;

	private WaterfallConfig() {
	}

	public static void load() {
		wetInWaterSeconds = DEFAULT_WET_IN_WATER_SECONDS;
		wetInRainSeconds = DEFAULT_WET_IN_RAIN_SECONDS;
		dryInSunSeconds = DEFAULT_DRY_IN_SUN_SECONDS;
		Path path = path();
		try {
			Files.createDirectories(path.getParent());
			if (!Files.exists(path)) {
				saveDefaults(path);
				return;
			}
			String text = Files.readString(path, StandardCharsets.UTF_8);
			JsonElement parsed = com.google.gson.JsonParser.parseString(text);
			if (!parsed.isJsonObject()) {
				return;
			}
			JsonObject object = parsed.getAsJsonObject();
			wetInWaterSeconds = readInt(object, "wetInWaterSeconds", DEFAULT_WET_IN_WATER_SECONDS, 1, 600);
			wetInRainSeconds = readInt(object, "wetInRainSeconds", DEFAULT_WET_IN_RAIN_SECONDS, 1, 3600);
			dryInSunSeconds = readInt(object, "dryInSunSeconds", DEFAULT_DRY_IN_SUN_SECONDS, 1, 3600);
		} catch (Exception exception) {
			Waterfall.LOGGER.warn("Could not read {}", path, exception);
		}
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("waterfall-server.json");
	}

	private static void saveDefaults(Path path) {
		JsonObject object = new JsonObject();
		object.addProperty("wetInWaterSeconds", wetInWaterSeconds);
		object.addProperty("wetInRainSeconds", wetInRainSeconds);
		object.addProperty("dryInSunSeconds", dryInSunSeconds);
		try {
			Files.writeString(path, Waterfall.GSON.toJson(object), StandardCharsets.UTF_8);
		} catch (Exception exception) {
			Waterfall.LOGGER.warn("Could not write default config {}", path, exception);
		}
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

	public static int wetInWaterSeconds() {
		return wetInWaterSeconds;
	}

	public static int wetInRainSeconds() {
		return wetInRainSeconds;
	}

	public static int dryInSunSeconds() {
		return dryInSunSeconds;
	}
}


package com.yushifishish.waterfall.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.material.BlockStainCategory;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.IdentityHashMap;
import java.util.Map;

public final class BlockStainRegistry {
	private static final Map<Block, BlockStainCategory> CATEGORIES = new IdentityHashMap<>();
	private static final String RESOURCE = "/data/waterfall/block_stains.json";

	private BlockStainRegistry() {
	}

	public static void load() {
		CATEGORIES.clear();
		try (InputStreamReader reader = new InputStreamReader(
				BlockStainRegistry.class.getResourceAsStream(RESOURCE), StandardCharsets.UTF_8)) {
			JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
			JsonObject categories = root.getAsJsonObject("categories");
			for (String key : categories.keySet()) {
				BlockStainCategory category = switch (key) {
					case "none" -> BlockStainCategory.NONE;
					case "dust" -> BlockStainCategory.DUST;
					case "mud" -> BlockStainCategory.MUD;
					case "sand" -> BlockStainCategory.SAND;
					case "slime" -> BlockStainCategory.SLIME;
					case "cleaner" -> BlockStainCategory.CLEANER;
					default -> null;
				};
				if (category == null) {
					Waterfall.LOGGER.warn("Unknown block stain category {}", key);
					continue;
				}
				for (JsonElement element : categories.getAsJsonArray(key)) {
					ResourceLocation id = ResourceLocation.tryParse(element.getAsString());
					if (id == null || !BuiltInRegistries.BLOCK.containsKey(id)) {
						Waterfall.LOGGER.warn("Unknown block id in block_stains.json: {}", element.getAsString());
						continue;
					}
					CATEGORIES.put(BuiltInRegistries.BLOCK.get(id), category);
				}
			}
			Waterfall.LOGGER.info("Loaded block stain categories for {} blocks", CATEGORIES.size());
		} catch (Exception exception) {
			Waterfall.LOGGER.error("Could not load {}", RESOURCE, exception);
		}
	}

	public static BlockStainCategory get(BlockState state) {
		if (state.getBlock() == Blocks.FARMLAND && state.getValue(FarmBlock.MOISTURE) > 0) {
			return BlockStainCategory.MUD;
		}
		return CATEGORIES.getOrDefault(state.getBlock(), BlockStainCategory.DUST);
	}
}

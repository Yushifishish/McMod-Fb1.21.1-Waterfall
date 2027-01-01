package com.yushifishish.waterfall.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.client.ClientSkinTags;
import com.yushifishish.waterfall.client.ClientWetness;
import com.yushifishish.waterfall.client.WaterfallClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class WetTextureManager {
	private static final class Entry {
		final ResourceLocation texture;
		final int sourceHash;
		final long wetKey;
		final int tagVersion;
		final int configVersion;

		Entry(ResourceLocation texture, int sourceHash, long wetKey, int tagVersion, int configVersion) {
			this.texture = texture;
			this.sourceHash = sourceHash;
			this.wetKey = wetKey;
			this.tagVersion = tagVersion;
			this.configVersion = configVersion;
		}
	}

	private static final Map<UUID, Entry> ACTIVE = new HashMap<>();
	private static int ticks;

	private WetTextureManager() {
	}

	public static ResourceLocation textureFor(UUID player) {
		Entry entry = ACTIVE.get(player);
		return entry == null ? null : entry.texture;
	}

	public static void tick(Minecraft minecraft) {
		if (minecraft.level == null) {
			clear();
			return;
		}
		ticks++;
		boolean checkSkins = ticks % 20 == 0;
		Set<UUID> present = new HashSet<>();
		for (AbstractClientPlayer player : minecraft.level.players()) {
			present.add(player.getUUID());
			update(player, minecraft, checkSkins);
		}
		if (ACTIVE.isEmpty()) {
			return;
		}
		List<UUID> removed = new ArrayList<>();
		for (UUID uuid : ACTIVE.keySet()) {
			if (!present.contains(uuid)) {
				removed.add(uuid);
			}
		}
		for (UUID uuid : removed) {
			remove(uuid, minecraft);
		}
	}

	private static void update(AbstractClientPlayer player, Minecraft minecraft, boolean checkSkins) {
		UUID uuid = player.getUUID();
		byte[] levels = ClientWetness.get(uuid);
		long wetKey = wetKey(levels);
		Entry entry = ACTIVE.get(uuid);
		if (!WaterfallClientConfig.enabled || wetKey == 0) {
			if (entry != null) {
				remove(uuid, minecraft);
			}
			return;
		}
		int tagVersion = ClientSkinTags.version(uuid);
		int configVersion = WaterfallClientConfig.version();
		if (entry != null && entry.wetKey == wetKey && entry.tagVersion == tagVersion
				&& entry.configVersion == configVersion && !checkSkins) {
			return;
		}
		if (entry == null && ticks % 5 != 0 && !checkSkins) {
			return;
		}
		NativeImage source = SkinImages.load(player.getSkin());
		if (source == null) {
			return;
		}
		try {
			SkinClassification classification = SkinClassification.create(source);
			if (classification == null) {
				return;
			}
			if (entry != null && entry.sourceHash == classification.skinHash && entry.wetKey == wetKey
					&& entry.tagVersion == tagVersion && entry.configVersion == configVersion) {
				return;
			}
			Map<Integer, Byte> overrides = overridesFor(uuid, classification);
			NativeImage wetImage = makeWetImage(source, classification, levels, overrides);
			if (wetImage == null) {
				remove(uuid, minecraft);
				return;
			}
			ResourceLocation textureId = Waterfall.id("wet/" + uuid.toString().replace("-", ""));
			TextureManager textureManager = minecraft.getTextureManager();
			if (entry != null) {
				textureManager.release(entry.texture);
			}
			textureManager.register(textureId, new DynamicTexture(wetImage));
			ACTIVE.put(uuid, new Entry(textureId, classification.skinHash, wetKey, tagVersion, configVersion));
		} catch (RuntimeException exception) {
			Waterfall.LOGGER.warn("Could not rebuild wet skin for {}", uuid, exception);
		} finally {
			source.close();
		}
	}

	private static Map<Integer, Byte> overridesFor(UUID uuid, SkinClassification classification) {
		ClientSkinTags.TagData tags = ClientSkinTags.get(uuid);
		if (tags == null || tags.width() != classification.width || tags.height() != classification.height) {
			return Collections.emptyMap();
		}
		if (tags.skinHash() != 0 && tags.skinHash() != classification.skinHash) {
			return Collections.emptyMap();
		}
		return tags.overrides();
	}

	private static long wetKey(byte[] levels) {
		if (levels == null || levels.length != 6) {
			return 0L;
		}
		long key = 0L;
		boolean any = false;
		for (int i = 0; i < levels.length; i++) {
			int quantized = Math.round((levels[i] & 0xFF) * 15.0F / 255.0F);
			if (quantized > 0) {
				any = true;
			}
			key |= (long) quantized << (i * 4);
		}
		return any ? key : 0L;
	}

	private static NativeImage makeWetImage(NativeImage source, SkinClassification classification,
											byte[] levels, Map<Integer, Byte> overrides) {
		NativeImage output = SkinImages.copy(source);
		boolean changed = false;
		for (int y = 0; y < classification.height; y++) {
			for (int x = 0; x < classification.width; x++) {
				int index = y * classification.width + x;
				if (!classification.allowed[index] || !classification.opaque[index]) {
					continue;
				}
				byte role = classification.effectiveRole(index, overrides);
				if (role < SkinClassification.CLOTHES || role > SkinClassification.SKIN) {
					continue;
				}
				float wetness = classification.wetnessFor(index, levels);
				if (wetness <= 0.0F) {
					continue;
				}
				float darkness = switch (role) {
					case SkinClassification.CLOTHES -> WaterfallClientConfig.clothesDarkeningPercent / 100.0F;
					case SkinClassification.HAIR -> WaterfallClientConfig.hairDarkeningPercent / 100.0F;
					default -> WaterfallClientConfig.skinDarkeningPercent / 100.0F;
				};
				int original = source.getPixelRGBA(x, y);
				int alpha = (original >>> 24) & 0xFF;
				int blue = (original >>> 16) & 0xFF;
				int green = (original >>> 8) & 0xFF;
				int red = original & 0xFF;
				float factor = 1.0F - darkness * wetness;
				float tint = 0.06F * wetness;
				int wetRed = Math.round(red * factor * (1.0F - tint) + 90.0F * tint);
				int wetGreen = Math.round(green * factor * (1.0F - tint) + 122.0F * tint);
				int wetBlue = Math.round(blue * factor * (1.0F - tint) + 150.0F * tint);
				if (WaterfallClientConfig.droplets && wetness > 0.25F) {
					int hash = x * 73856093 ^ y * 19349663 ^ 0x5BD1E995;
					hash ^= hash >>> 15;
					hash *= 0x2C1B3C6D;
					hash ^= hash >>> 12;
					if ((hash & 0x3F) == 0) {
						float highlight = 0.28F * wetness;
						wetRed = Math.round(wetRed * (1.0F - highlight) + 198.0F * highlight);
						wetGreen = Math.round(wetGreen * (1.0F - highlight) + 224.0F * highlight);
						wetBlue = Math.round(wetBlue * (1.0F - highlight) + 238.0F * highlight);
					}
				}
				int packed = clamp(alpha) << 24 | clamp(wetBlue) << 16 | clamp(wetGreen) << 8 | clamp(wetRed);
				if (packed != original) {
					output.setPixelRGBA(x, y, packed);
					changed = true;
				}
			}
		}
		if (!changed) {
			output.close();
			return null;
		}
		return output;
	}

	private static int clamp(int value) {
		return Math.max(0, Math.min(255, value));
	}

	public static void clear() {
		if (ACTIVE.isEmpty()) {
			return;
		}
		TextureManager textureManager = Minecraft.getInstance().getTextureManager();
		for (Entry entry : ACTIVE.values()) {
			textureManager.release(entry.texture);
		}
		ACTIVE.clear();
	}

	private static void remove(UUID uuid, Minecraft minecraft) {
		Entry entry = ACTIVE.remove(uuid);
		if (entry != null) {
			minecraft.getTextureManager().release(entry.texture);
		}
	}
}


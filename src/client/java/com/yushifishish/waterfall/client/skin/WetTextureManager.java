package com.yushifishish.waterfall.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.body.BodyPart;
import com.yushifishish.waterfall.client.ClientDirt;
import com.yushifishish.waterfall.client.ClientSkinTags;
import com.yushifishish.waterfall.client.ClientWetness;
import com.yushifishish.waterfall.client.WaterfallClientConfig;
import com.yushifishish.waterfall.material.StainKind;
import com.yushifishish.waterfall.network.DirtSyncPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class WetTextureManager {
	private static final class Entry {
		final ResourceLocation texture;
		final int sourceHash;
		final long wetKey;
		final long dirtKey;
		final PlayerSkin.Model model;
		final int hairFilmBucket;
		final int tagVersion;
		final int configVersion;

		Entry(ResourceLocation texture, int sourceHash, long wetKey, long dirtKey,
			  PlayerSkin.Model model, int hairFilmBucket, int tagVersion, int configVersion) {
			this.texture = texture;
			this.sourceHash = sourceHash;
			this.wetKey = wetKey;
			this.dirtKey = dirtKey;
			this.model = model;
			this.hairFilmBucket = hairFilmBucket;
			this.tagVersion = tagVersion;
			this.configVersion = configVersion;
		}
	}

	private static final Map<UUID, Entry> ACTIVE = new HashMap<>();
	private static final Map<UUID, Float> HAIR_FILM = new HashMap<>();
	private static final Set<UUID> LOGGED_STATE = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> LOGGED_SOURCE_MISSING = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> LOGGED_BAD_SKIN = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> LOGGED_BUILT = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> LOGGED_THIRD_PERSON = ConcurrentHashMap.newKeySet();
	private static final Set<UUID> LOGGED_HAND = ConcurrentHashMap.newKeySet();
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
		HAIR_FILM.keySet().removeIf(uuid -> !present.contains(uuid));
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
		byte[] wetLevels = ClientWetness.get(uuid);
		byte[] dirtLevels = ClientDirt.get(uuid);
		long wetKey = wetKey(wetLevels);
		long dirtKey = dirtKey(dirtLevels);
		float hairFilm = HAIR_FILM.getOrDefault(uuid, 0.0F);
		boolean hairWet = wetLevels != null && wetLevels[BodyPart.HEAD.index()] != 0;
		if (player.isInWater() && hairWet) {
			hairFilm = Math.min(1.0F, hairFilm + 0.25F);
		} else {
			hairFilm = Math.max(0.0F, hairFilm - 0.12F);
		}
		if (hairFilm <= 0.0F) {
			HAIR_FILM.remove(uuid);
		} else {
			HAIR_FILM.put(uuid, hairFilm);
		}
		int hairFilmBucket = Math.round(hairFilm * 8.0F);
		PlayerSkin playerSkin = player.getSkin();
		PlayerSkin.Model model = playerSkin.model();
		Entry entry = ACTIVE.get(uuid);
		if (player == minecraft.player && (wetKey != 0 || dirtKey != 0) && LOGGED_STATE.add(uuid)) {
			Waterfall.LOGGER.info("Client effect state for {}: wetKey={}, dirtKey={}", uuid, wetKey, dirtKey);
		}
		if (!WaterfallClientConfig.enabled || (wetKey == 0 && dirtKey == 0)) {
			if (entry != null) {
				remove(uuid, minecraft);
			}
			return;
		}
		int tagVersion = ClientSkinTags.version(uuid);
		int configVersion = WaterfallClientConfig.version();
		if (entry != null && entry.wetKey == wetKey && entry.dirtKey == dirtKey
				&& entry.model == model
				&& entry.hairFilmBucket == hairFilmBucket
				&& entry.tagVersion == tagVersion
				&& entry.configVersion == configVersion && !checkSkins) {
			return;
		}
		if (entry == null && ticks % 5 != 0 && !checkSkins) {
			return;
		}
		NativeImage source = SkinImages.load(playerSkin);
		if (source == null) {
			if (LOGGED_SOURCE_MISSING.add(uuid)) {
				Waterfall.LOGGER.info("Effect texture waiting for readable skin: {}", uuid);
			}
			return;
		}
		try {
			SkinClassification classification = SkinClassification.create(source, model);
			if (classification == null) {
				if (LOGGED_BAD_SKIN.add(uuid)) {
					Waterfall.LOGGER.info("Effect texture skipped: unsupported skin layout {}x{} for {}",
							source.getWidth(), source.getHeight(), uuid);
				}
				return;
			}
			if (entry != null && entry.sourceHash == classification.skinHash && entry.wetKey == wetKey
					&& entry.dirtKey == dirtKey && entry.model == model
					&& entry.hairFilmBucket == hairFilmBucket
					&& entry.tagVersion == tagVersion && entry.configVersion == configVersion) {
				return;
			}
			Map<Integer, Byte> overrides = overridesFor(uuid, classification);
			NativeImage effectImage = makeEffectImage(source, classification, wetLevels, dirtLevels,
					overrides, hairFilmBucket / 8.0F);
			if (effectImage == null) {
				remove(uuid, minecraft);
				return;
			}
			ResourceLocation textureId = Waterfall.id("wet/" + uuid.toString().replace("-", ""));
			TextureManager textureManager = minecraft.getTextureManager();
			if (entry != null) {
				textureManager.release(entry.texture);
			}
			textureManager.register(textureId, new DynamicTexture(effectImage));
			ACTIVE.put(uuid, new Entry(textureId, classification.skinHash, wetKey, dirtKey,
					model, hairFilmBucket, tagVersion, configVersion));
			if (LOGGED_BUILT.add(uuid)) {
				Waterfall.LOGGER.info("Effect texture ready for {} (wetKey={}, dirtKey={})",
						uuid, wetKey, dirtKey);
			}
		} catch (RuntimeException exception) {
			Waterfall.LOGGER.warn("Could not rebuild effect skin for {}", uuid, exception);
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

	private static long dirtKey(byte[] levels) {
		if (levels == null || levels.length != DirtSyncPayload.LEVEL_COUNT) {
			return 0L;
		}
		long hash = 0xCBF29CE484222325L;
		boolean any = false;
		for (byte level : levels) {
			int quantized = Math.round((level & 0xFF) * 15.0F / 255.0F);
			if (quantized > 0) {
				any = true;
			}
			hash ^= quantized;
			hash *= 0x100000001B3L;
		}
		return any ? hash : 0L;
	}

	private static NativeImage makeEffectImage(NativeImage source, SkinClassification classification,
											   byte[] wetLevels, byte[] dirtLevels,
											   Map<Integer, Byte> overrides, float hairFilm) {
		NativeImage output = SkinImages.copy(source);
		boolean changed = false;
		for (int y = 0; y < classification.height; y++) {
			for (int x = 0; x < classification.width; x++) {
				int index = y * classification.width + x;
				if (!classification.opaque[index]) {
					continue;
				}
				byte wetRole = classification.effectiveRole(index, overrides);
				byte dirtRole = classification.dirtRole(index, overrides);
				boolean wetVisible = wetRole >= SkinClassification.CLOTHES && wetRole <= SkinClassification.SKIN;
				boolean dirtVisible = dirtRole >= SkinClassification.CLOTHES && dirtRole <= SkinClassification.SKIN;
				if (!wetVisible && !dirtVisible) {
					continue;
				}
				int original = source.getPixelRGBA(x, y);
				int alpha = (original >>> 24) & 0xFF;
				int blue = (original >>> 16) & 0xFF;
				int green = (original >>> 8) & 0xFF;
				int red = original & 0xFF;
				float originalLuma = (red * 0.299F + green * 0.587F + blue * 0.114F) / 255.0F;
				if (wetVisible) {
					float wetness = classification.wetnessFor(index, wetLevels);
					if (wetness > 0.0F) {
						float darkness = switch (wetRole) {
							case SkinClassification.CLOTHES -> WaterfallClientConfig.clothesDarkeningPercent / 100.0F;
							case SkinClassification.HAIR -> WaterfallClientConfig.hairDarkeningPercent / 100.0F;
							default -> WaterfallClientConfig.skinDarkeningPercent / 100.0F;
						};
						float factor = 1.0F - darkness * wetness;
						float tint = 0.06F * wetness;
						red = Math.round(red * factor * (1.0F - tint) + 90.0F * tint);
						green = Math.round(green * factor * (1.0F - tint) + 122.0F * tint);
						blue = Math.round(blue * factor * (1.0F - tint) + 150.0F * tint);
						if (WaterfallClientConfig.droplets && wetness > 0.25F) {
							int hash = x * 73856093 ^ y * 19349663 ^ 0x5BD1E995;
							hash ^= hash >>> 15;
							hash *= 0x2C1B3C6D;
							hash ^= hash >>> 12;
							if ((hash & 0x3F) == 0) {
								float highlight = 0.28F * wetness;
								red = Math.round(red * (1.0F - highlight) + 198.0F * highlight);
								green = Math.round(green * (1.0F - highlight) + 224.0F * highlight);
								blue = Math.round(blue * (1.0F - highlight) + 238.0F * highlight);
							}
						}
						if (wetRole == SkinClassification.HAIR && hairFilm > 0.0F) {
							float film = hairFilm * 0.20F * Math.min(1.0F, wetness * 2.0F);
							red = mix(red, 202, film);
							green = mix(green, 224, film);
							blue = mix(blue, 236, film);
						}
						if (wetRole == SkinClassification.CLOTHES) {
							float wetLuma = (red * 0.299F + green * 0.587F + blue * 0.114F);
							float saturation = 1.0F + WaterfallClientConfig.clothesSaturationPercent
									/ 100.0F * wetness;
							red = clamp(Math.round(wetLuma + (red - wetLuma) * saturation));
							green = clamp(Math.round(wetLuma + (green - wetLuma) * saturation));
							blue = clamp(Math.round(wetLuma + (blue - wetLuma) * saturation));

							float curve = 1.0F - (1.0F - wetness) * (1.0F - wetness);
							float reveal = WaterfallClientConfig.clothesRevealPercent / 100.0F * curve;
							reveal = Math.max(0.0F, Math.min(1.0F, reveal));

							float detail = 1.0F + WaterfallClientConfig.clothesDetailPercent / 100.0F
									* wetness * (originalLuma - 0.5F) * 1.5F;
							detail = Math.min(1.0F, detail);
							int targetRed;
							int targetGreen;
							int targetBlue;
							if (classification.whiteOnly(index)) {
								targetRed = 255;
								targetGreen = 255;
								targetBlue = 255;
							} else {
								int skin = classification.skinColor;
								targetRed = clamp(Math.round(((skin >>> 16) & 0xFF) * detail));
								targetGreen = clamp(Math.round(((skin >>> 8) & 0xFF) * detail));
								targetBlue = clamp(Math.round((skin & 0xFF) * detail));
							}
							red = Math.round(red * (1.0F - reveal) + targetRed * reveal);
							green = Math.round(green * (1.0F - reveal) + targetGreen * reveal);
							blue = Math.round(blue * (1.0F - reveal) + targetBlue * reveal);

							float sheen = WaterfallClientConfig.clothesSheenPercent / 100.0F
									* wetness * (0.25F + 0.75F * originalLuma);
							sheen = Math.max(0.0F, Math.min(1.0F, sheen));
							red = mix(red, 210, sheen);
							green = mix(green, 228, sheen);
							blue = mix(blue, 240, sheen);
						}
					}
				}
				if (dirtVisible) {
					for (StainKind kind : StainKind.values()) {
						float level = classification.dirtFor(index, dirtLevels, kind);
						float amount = (float) Math.pow(level, 0.30F) * dirtStrength(dirtRole, kind)
								* dirtTexelVariation(x, y);
						amount = Math.min(1.0F, amount);
						if (amount <= 0.0F) {
							continue;
						}
						red = mix(red, STAIN_RED[kind.index()], amount);
						green = mix(green, STAIN_GREEN[kind.index()], amount);
						blue = mix(blue, STAIN_BLUE[kind.index()], amount);
					}
				}
				int packed = clamp(alpha) << 24 | clamp(blue) << 16 | clamp(green) << 8 | clamp(red);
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

	private static final int[] STAIN_RED = {150, 72, 210, 170};
	private static final int[] STAIN_GREEN = {138, 46, 184, 190};
	private static final int[] STAIN_BLUE = {120, 28, 116, 60};

	private static float dirtStrength(byte role, StainKind kind) {
		float base = switch (kind) {
			case DUST -> 0.92F;
			case MUD -> 0.90F;
			case SAND -> 0.84F;
			case SLIME -> 0.86F;
		};
		float material = switch (role) {
			case SkinClassification.CLOTHES -> 1.0F;
			case SkinClassification.HAIR -> 0.74F;
			case SkinClassification.SKIN -> 0.60F;
			default -> 0.0F;
		};
		return base * material;
	}

	private static float dirtTexelVariation(int x, int y) {
		int hash = x * 374761393 + y * 668265263;
		hash = (hash ^ (hash >>> 13)) * 1274126177;
		hash ^= hash >>> 16;
		return 0.87F + (hash & 0xFF) * (0.26F / 255.0F);
	}

	private static int mix(int base, int target, float amount) {
		return Math.round(base * (1.0F - amount) + target * amount);
	}

	private static int clamp(int value) {
		return Math.max(0, Math.min(255, value));
	}

	public static void clear() {
		LOGGED_STATE.clear();
		LOGGED_SOURCE_MISSING.clear();
		LOGGED_BAD_SKIN.clear();
		LOGGED_BUILT.clear();
		LOGGED_THIRD_PERSON.clear();
		LOGGED_HAND.clear();
		HAIR_FILM.clear();
		if (ACTIVE.isEmpty()) {
			return;
		}
		TextureManager textureManager = Minecraft.getInstance().getTextureManager();
		for (Entry entry : ACTIVE.values()) {
			textureManager.release(entry.texture);
		}
		ACTIVE.clear();
	}

	public static void logThirdPersonUse(UUID uuid) {
		if (LOGGED_THIRD_PERSON.add(uuid)) {
			Waterfall.LOGGER.info("Third-person renderer is using effect texture for {}", uuid);
		}
	}

	public static void logFirstPersonUse(UUID uuid) {
		if (LOGGED_HAND.add(uuid)) {
			Waterfall.LOGGER.info("First-person hand renderer is using effect texture for {}", uuid);
		}
	}

	private static void remove(UUID uuid, Minecraft minecraft) {
		Entry entry = ACTIVE.remove(uuid);
		if (entry != null) {
			minecraft.getTextureManager().release(entry.texture);
		}
	}
}

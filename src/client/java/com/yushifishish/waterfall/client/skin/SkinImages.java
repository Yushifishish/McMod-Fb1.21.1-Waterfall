package com.yushifishish.waterfall.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.material.SkinTagLimits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.io.File;
import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class SkinImages {
	private static final Set<String> REPORTED_READ = ConcurrentHashMap.newKeySet();
	private static final Set<String> REPORTED_MISSING = ConcurrentHashMap.newKeySet();

	private SkinImages() {
	}

	/**
	 * Returns an owned copy of the skin pixels. The live texture's image is
	 * never modified. Only standard skin buffer sizes are accepted.
	 */
	public static NativeImage load(PlayerSkin skin) {
		if (skin == null || skin.texture() == null) {
			return null;
		}
		Minecraft minecraft = Minecraft.getInstance();
		AbstractTexture texture = minecraft.getTextureManager().getTexture(skin.texture());
		NativeImage pixels = texturePixels(texture);
		if (pixels != null) {
			if (REPORTED_READ.add(skin.texture().toString())) {
				Waterfall.LOGGER.info("Skin image read: {} via {} ({}x{}), model {}",
						skin.texture(), texture == null ? "null" : texture.getClass().getName(),
						pixels.getWidth(), pixels.getHeight(), skin.model());
			}
			if (pixels.getWidth() > SkinTagLimits.MAX_DIMENSION
					|| pixels.getHeight() > SkinTagLimits.MAX_DIMENSION) {
				return null;
			}
			return copy(pixels);
		}
		NativeImage cachedPixels = cacheFilePixels(texture);
		if (cachedPixels != null) {
			if (cachedPixels.getWidth() > SkinTagLimits.MAX_DIMENSION
					|| cachedPixels.getHeight() > SkinTagLimits.MAX_DIMENSION) {
				cachedPixels.close();
				return null;
			}
			if (REPORTED_READ.add(skin.texture().toString())) {
				Waterfall.LOGGER.info("Skin image read: {} via HttpTexture cache file ({}x{}), model {}",
						skin.texture(), cachedPixels.getWidth(), cachedPixels.getHeight(), skin.model());
			}
			return cachedPixels;
		}
		try {
			Optional<Resource> resource = minecraft.getResourceManager().getResource(skin.texture());
			if (resource.isPresent()) {
				try (InputStream input = resource.get().open()) {
					NativeImage image = NativeImage.read(input);
					if (image.getWidth() > SkinTagLimits.MAX_DIMENSION
							|| image.getHeight() > SkinTagLimits.MAX_DIMENSION) {
						image.close();
						return null;
					}
					if (REPORTED_READ.add(skin.texture().toString())) {
						Waterfall.LOGGER.info("Skin image read: {} via ResourceManager ({}x{}), model {}",
								skin.texture(), image.getWidth(), image.getHeight(), skin.model());
					}
					return image;
				}
			}
		} catch (Exception ignored) {
			// A crop or HttpTexture that is not ready yet simply falls back to
			// the original texture; the texture manager retries later.
		}
		if (REPORTED_MISSING.add(skin.texture().toString())) {
			Waterfall.LOGGER.info("Skin image NOT readable: {} (texture class {}, model {})",
					skin.texture(), texture == null ? "null" : texture.getClass().getName(), skin.model());
		}
		return null;
	}

	/**
	 * Vanilla 1.21.1 HttpTexture normally keeps pixels only in the texture
	 * after upload. Its constructor does retain the cache file, however, so
	 * read that file as a fallback for loaders that never create a
	 * DynamicTexture.
	 */
	private static NativeImage cacheFilePixels(AbstractTexture texture) {
		if (texture == null) {
			return null;
		}
		for (Class<?> type = texture.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
			for (Field field : type.getDeclaredFields()) {
				if (Modifier.isStatic(field.getModifiers()) || !File.class.isAssignableFrom(field.getType())) {
					continue;
				}
				try {
					field.setAccessible(true);
					Object value = field.get(texture);
					if (value instanceof File file && file.isFile()) {
						try (InputStream input = new FileInputStream(file)) {
							return NativeImage.read(input);
						}
					}
				} catch (ReflectiveOperationException | RuntimeException | java.io.IOException ignored) {
					// Try another cache-file field or the resource-manager path.
				}
			}
		}
		return null;
	}

	private static NativeImage texturePixels(AbstractTexture texture) {
		if (texture instanceof DynamicTexture dynamic) {
			NativeImage pixels = dynamic.getPixels();
			if (pixels != null) {
				return pixels;
			}
		}
		return embeddedPixels(texture);
	}

	/**
	 * Some skin providers (notably CustomSkinLoader on 1.21.1) use a
	 * ReloadableTexture instead of a DynamicTexture. The loaded pixels are then
	 * held in an implementation-specific NativeImage field. Prefer the public
	 * DynamicTexture API, but fall back to finding that field so those skins
	 * remain readable.
	 */
	private static NativeImage embeddedPixels(Object texture) {
		if (texture == null) {
			return null;
		}
		for (Class<?> type = texture.getClass(); type != null && type != Object.class; type = type.getSuperclass()) {
			for (Field field : type.getDeclaredFields()) {
				if (Modifier.isStatic(field.getModifiers()) || field.getType().isPrimitive()) {
					continue;
				}
				Object value;
				try {
					field.setAccessible(true);
					value = field.get(texture);
				} catch (ReflectiveOperationException | RuntimeException ignored) {
					continue;
				}
				if (value instanceof NativeImage image) {
					return image;
				}
				if (value == null || !value.getClass().getName().contains("NativeImage")) {
					continue;
				}
				try {
					Method getter = value.getClass().getMethod("getImage");
					if (getter.getParameterCount() == 0
							&& NativeImage.class.isAssignableFrom(getter.getReturnType())) {
						Object inner = getter.invoke(value);
						if (inner instanceof NativeImage image) {
							return image;
						}
					}
				} catch (ReflectiveOperationException | RuntimeException ignored) {
					// Not a readable image wrapper.
				}
			}
		}
		return null;
	}

	public static NativeImage copy(NativeImage source) {
		NativeImage copy = new NativeImage(source.getWidth(), source.getHeight(), false);
		for (int y = 0; y < source.getHeight(); y++) {
			for (int x = 0; x < source.getWidth(); x++) {
				copy.setPixelRGBA(x, y, source.getPixelRGBA(x, y));
			}
		}
		return copy;
	}

	public static void closeQuietly(NativeImage image) {
		if (image != null) {
			image.close();
		}
	}
}

package com.yushifishish.waterfall.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.yushifishish.waterfall.material.SkinTagLimits;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.server.packs.resources.Resource;

import java.io.InputStream;
import java.util.Optional;

public final class SkinImages {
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
		if (texture instanceof DynamicTexture dynamic) {
			NativeImage pixels = dynamic.getPixels();
			if (pixels != null) {
				if (pixels.getWidth() > SkinTagLimits.MAX_DIMENSION
						|| pixels.getHeight() > SkinTagLimits.MAX_DIMENSION) {
					return null;
				}
				return copy(pixels);
			}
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
					return image;
				}
			}
		} catch (Exception ignored) {
			// A crop or HttpTexture that is not ready yet simply falls back to
			// the original texture; the texture manager retries later.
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


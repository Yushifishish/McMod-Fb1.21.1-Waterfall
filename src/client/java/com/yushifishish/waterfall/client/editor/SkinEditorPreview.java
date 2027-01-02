package com.yushifishish.waterfall.client.editor;

import net.minecraft.resources.ResourceLocation;

/**
 * Temporary texture override used while rendering the 3D character in the
 * skin editor. The preview must show the editor's baked material overlay, not
 * the wet/dirty player texture or the original skin.
 */
public final class SkinEditorPreview {
	private static ResourceLocation texture;

	private SkinEditorPreview() {
	}

	public static void begin(ResourceLocation previewTexture) {
		texture = previewTexture;
	}

	public static void end() {
		texture = null;
	}

	public static ResourceLocation texture() {
		return texture;
	}
}

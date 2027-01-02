package com.yushifishish.waterfall.client.editor;

import com.mojang.blaze3d.platform.NativeImage;
import com.yushifishish.waterfall.client.ClientSkinTags;
import com.yushifishish.waterfall.client.skin.SkinClassification;
import com.yushifishish.waterfall.client.skin.SkinImages;
import com.yushifishish.waterfall.material.Material;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Map;

public final class SkinEditSession implements AutoCloseable {
	private static final int MAX_UNDO = 20;
	private static final int CLOTHES_OVERLAY = pack(92, 158, 255, 170);
	private static final int HAIR_OVERLAY = pack(255, 152, 88, 175);
	private static final int SKIN_OVERLAY = pack(255, 226, 126, 155);
	private static final int EXCLUDED_OVERLAY = pack(172, 172, 172, 160);
	private static final int FORBIDDEN_OVERLAY = pack(228, 82, 82, 200);

	private final NativeImage source;
	private final SkinClassification classification;
	private final byte[] overrides;
	private final Deque<byte[]> undo = new ArrayDeque<>();
	private final boolean outdated;
	private boolean dirty;

	public SkinEditSession(NativeImage source, SkinClassification classification,
						   ClientSkinTags.TagData tags) {
		this.source = source;
		this.classification = classification;
		this.overrides = new byte[classification.width * classification.height];
		boolean oldSkin = false;
		if (tags != null && tags.width() == classification.width && tags.height() == classification.height) {
			if (tags.skinHash() != 0 && tags.skinHash() != classification.skinHash) {
				oldSkin = !tags.overrides().isEmpty();
			} else {
				for (Map.Entry<Integer, Byte> entry : tags.overrides().entrySet()) {
					int index = entry.getKey();
					byte role = entry.getValue();
					if (index >= 0 && index < this.overrides.length && role >= 1 && role <= 4) {
						this.overrides[index] = role;
					}
				}
			}
		} else if (tags != null && tags.width() != 0) {
			oldSkin = !tags.overrides().isEmpty();
		}
		this.outdated = oldSkin;
	}

	public int width() {
		return this.classification.width;
	}

	public int height() {
		return this.classification.height;
	}

	public int skinHash() {
		return this.classification.skinHash;
	}

	public SkinClassification classification() {
		return this.classification;
	}

	public byte[] overrides() {
		return this.overrides;
	}

	public boolean outdated() {
		return this.outdated;
	}

	public boolean dirty() {
		return this.dirty;
	}

	public void markSent() {
		this.dirty = false;
	}

	public NativeImage previewImage() {
		NativeImage preview = SkinImages.copy(this.source);
		for (int y = 0; y < this.classification.height; y++) {
			for (int x = 0; x < this.classification.width; x++) {
				int index = y * this.classification.width + x;
				if (!this.classification.opaque[index] || this.classification.partMask[index] == 0) {
					preview.setPixelRGBA(x, y, 0);
				}
			}
		}
		return preview;
	}

	public boolean paintable(int x, int y) {
		if (x < 0 || y < 0 || x >= this.classification.width || y >= this.classification.height) {
			return false;
		}
		return this.classification.paintable(y * this.classification.width + x);
	}

	public boolean paint(int x, int y, int role) {
		if (!this.paintable(x, y) || role < 0 || role > 4) {
			return false;
		}
		int index = y * this.classification.width + x;
		if (this.overrides[index] == (byte) role) {
			return false;
		}
		this.overrides[index] = (byte) role;
		this.dirty = true;
		return true;
	}

	public boolean paintLine(int x0, int y0, int x1, int y1, int role) {
		boolean changed = false;
		int dx = Math.abs(x1 - x0);
		int dy = Math.abs(y1 - y0);
		int sx = x0 < x1 ? 1 : -1;
		int sy = y0 < y1 ? 1 : -1;
		int error = dx - dy;
		while (true) {
			changed |= this.paint(x0, y0, role);
			if (x0 == x1 && y0 == y1) {
				break;
			}
			int twice = error * 2;
			if (twice > -dy) {
				error -= dy;
				x0 += sx;
			}
			if (twice < dx) {
				error += dx;
				y0 += sy;
			}
		}
		return changed;
	}

	public void beginStroke() {
		if (this.undo.size() >= MAX_UNDO) {
			this.undo.removeLast();
		}
		this.undo.push(this.overrides.clone());
	}

	public boolean undo() {
		byte[] previous = this.undo.pollFirst();
		if (previous == null) {
			return false;
		}
		System.arraycopy(previous, 0, this.overrides, 0, this.overrides.length);
		this.dirty = true;
		return true;
	}

	public boolean canUndo() {
		return !this.undo.isEmpty();
	}

	public boolean resetAll() {
		boolean any = false;
		for (byte value : this.overrides) {
			if (value != 0) {
				any = true;
				break;
			}
		}
		if (!any) {
			return false;
		}
		this.beginStroke();
		Arrays.fill(this.overrides, (byte) 0);
		this.dirty = true;
		return true;
	}

	public NativeImage buildDisplayImage() {
		NativeImage display = previewImage();
		for (int y = 0; y < this.classification.height; y++) {
			for (int x = 0; x < this.classification.width; x++) {
				int index = y * this.classification.width + x;
				if (!this.classification.opaque[index] || this.classification.partMask[index] == 0) {
					continue;
				}
				Byte override = this.overrides[index] == 0 ? null : this.overrides[index];
				int role = override == null ? this.classification.autoRole[index] : override;
				int color = switch (role) {
					case SkinClassification.CLOTHES -> CLOTHES_OVERLAY;
					case SkinClassification.HAIR -> HAIR_OVERLAY;
					case SkinClassification.SKIN -> SKIN_OVERLAY;
					case SkinClassification.EXCLUDED -> EXCLUDED_OVERLAY;
					default -> 0;
				};
				if (!this.classification.allowed[index]) {
					color = color == 0 ? FORBIDDEN_OVERLAY : mixOverlay(color, FORBIDDEN_OVERLAY, 0.35F);
				}
				if (color != 0) {
					display.setPixelRGBA(x, y, tintDisplay(display.getPixelRGBA(x, y), color));
				}
			}
		}
		return display;
	}

	@Override
	public void close() {
		this.source.close();
		this.undo.clear();
	}

	private static int pack(int red, int green, int blue, int alpha) {
		return (alpha & 0xFF) << 24 | (blue & 0xFF) << 16 | (green & 0xFF) << 8 | red & 0xFF;
	}

	private static int mixOverlay(int base, int overlay, float amount) {
		int baseAlpha = (base >>> 24) & 0xFF;
		int baseBlue = (base >>> 16) & 0xFF;
		int baseGreen = (base >>> 8) & 0xFF;
		int baseRed = base & 0xFF;
		int overlayAlpha = (overlay >>> 24) & 0xFF;
		int overlayBlue = (overlay >>> 16) & 0xFF;
		int overlayGreen = (overlay >>> 8) & 0xFF;
		int overlayRed = overlay & 0xFF;
		return pack(
				Math.round(baseRed * (1.0F - amount) + overlayRed * amount),
				Math.round(baseGreen * (1.0F - amount) + overlayGreen * amount),
				Math.round(baseBlue * (1.0F - amount) + overlayBlue * amount),
				Math.round(baseAlpha * (1.0F - amount) + overlayAlpha * amount));
	}

	private static int tintDisplay(int base, int tint) {
		int baseAlpha = (base >>> 24) & 0xFF;
		float amount = ((tint >>> 24) & 0xFF) / 255.0F;
		return pack(
				Math.round((base & 0xFF) * (1.0F - amount) + (tint & 0xFF) * amount),
				Math.round(((base >>> 8) & 0xFF) * (1.0F - amount)
						+ ((tint >>> 8) & 0xFF) * amount),
				Math.round(((base >>> 16) & 0xFF) * (1.0F - amount)
						+ ((tint >>> 16) & 0xFF) * amount),
				baseAlpha);
	}

	public int roleAt(int x, int y) {
		if (x < 0 || y < 0 || x >= this.classification.width || y >= this.classification.height) {
			return Material.AUTO.id();
		}
		return this.overrides[y * this.classification.width + x] & 0xFF;
	}
}

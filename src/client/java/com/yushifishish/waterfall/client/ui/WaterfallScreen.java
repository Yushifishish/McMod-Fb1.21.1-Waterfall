package com.yushifishish.waterfall.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.client.ClientSkinTags;
import com.yushifishish.waterfall.client.WaterfallClientConfig;
import com.yushifishish.waterfall.client.editor.SkinEditSession;
import com.yushifishish.waterfall.client.editor.SkinEditorPreview;
import com.yushifishish.waterfall.client.skin.SkinClassification;
import com.yushifishish.waterfall.client.skin.SkinImages;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class WaterfallScreen extends Screen {
	public static final int TAB_EDITOR = 0;
	public static final int TAB_SETTINGS = 1;

	private static final int PINK = 0xFFFF7AB8;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GREY = 0xFFA8ADB8;
	private static final int DIM = 0xFF6E7480;
	private static final int YELLOW = 0xFFFFD37A;
	private static final int LEFT_BG = 0xFF1A1D24;
	private static final int RIGHT_BG = 0xFF101218;
	private static final int ACCENT = 0xFF3A6EA8;
	private static final String[] TOOL_KEYS = {
			"waterfall.ui.tool.auto",
			"waterfall.ui.tool.clothes",
			"waterfall.ui.tool.hair",
			"waterfall.ui.tool.skin",
			"waterfall.ui.tool.exclude",
			"waterfall.ui.tool.undo"
	};

	private final Screen parent;
	private int tab;

	private int leftWidth;
	private int contentX;
	private int contentWidth;
	private int toolWidth;
	private final int[] toolX = new int[6];
	private final int[] toolY = new int[6];
	private int saveX;
	private int saveY;
	private int saveWidth;
	private int resetX;
	private int resetY;
	private int resetWidth;
	private int settingsTop;
	private int settingsRowHeight;

	private SkinEditSession session;
	private ResourceLocation previewId;
	private ResourceLocation overlayId;
	private DynamicTexture overlayTexture;
	private boolean unsupported;
	private boolean overlayDirty;
	private long lastOverlayBuild;
	private long lastLoadAttempt;
	private byte tool;
	private boolean painting;
	private boolean showRoleOverlay = true;
	private int brushRole;
	private int lastPixelX = -1;
	private int lastPixelY = -1;
	private int previewX;
	private int previewY;
	private int previewWidth;
	private int previewHeight;
	private int previewTextureWidth;
	private int previewTextureHeight;
	private float previewScale;
	private String toast = "";
	private long toastAt;

	public WaterfallScreen(Screen parent, int tab) {
		super(Component.translatable("waterfall.ui.title"));
		this.parent = parent;
		this.tab = tab == TAB_EDITOR ? TAB_EDITOR : TAB_SETTINGS;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		this.layout();
		this.ensureEditor();
		graphics.fill(0, 0, this.width, this.height, RIGHT_BG);
		graphics.fill(0, 0, this.leftWidth, this.height, LEFT_BG);
		graphics.fill(this.leftWidth - 1, 0, this.leftWidth, this.height, 0xFF2A2F39);
		this.renderLeft(graphics, mouseX, mouseY);
		this.renderSidePreview(graphics, mouseX, mouseY);
		if (this.tab == TAB_EDITOR) {
			this.renderEditor(graphics, mouseX, mouseY);
		} else {
			this.renderSettings(graphics, mouseX, mouseY);
		}
	}

	private void layout() {
		this.leftWidth = Math.max(116, Math.min(220, this.width / 3));
		this.contentX = this.leftWidth + 12;
		this.contentWidth = this.width - this.contentX - 12;
		this.toolWidth = Math.max(38, Math.min(78, (this.contentWidth - 8) / 3));
		int gap = 4;
		int row1 = this.height - 88;
		int row2 = this.height - 66;
		for (int i = 0; i < 6; i++) {
			this.toolX[i] = this.contentX + (i % 3) * (this.toolWidth + gap);
			this.toolY[i] = i < 3 ? row1 : row2;
		}
		this.saveX = this.contentX;
		this.saveY = this.height - 42;
		this.saveWidth = 64;
		this.resetX = this.saveX + this.saveWidth + 6;
		this.resetY = this.saveY;
		this.resetWidth = 64;
		this.settingsTop = 46;
		this.settingsRowHeight = Math.max(16, Math.min(22, (this.height - 72) / 7));
	}

	private void renderLeft(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.pose().pushPose();
		graphics.pose().scale(2.0F, 2.0F, 1.0F);
		graphics.drawString(this.font, "Water", 8, 14, PINK, false);
		graphics.drawString(this.font, "fall", 8 + this.font.width("Water") + 4, 14, WHITE, false);
		graphics.pose().popPose();

		String[] labels = {this.text("waterfall.ui.materials"), this.text("waterfall.ui.settings")};
		for (int i = 0; i < labels.length; i++) {
			int x = 10;
			int y = 80 + i * 30;
			int w = this.leftWidth - 20;
			boolean selected = (i == 0 && this.tab == TAB_EDITOR) || (i == 1 && this.tab == TAB_SETTINGS);
			this.drawButton(graphics, x, y, w, 22, labels[i], selected,
					inside(mouseX, mouseY, x, y, w, 22), false);
		}
		if (this.tab == TAB_EDITOR) {
			int x = 10;
			int y = 146;
			int w = this.leftWidth - 20;
			String label = this.showRoleOverlay
					? this.text("waterfall.ui.editor.overlay.on")
					: this.text("waterfall.ui.editor.overlay.off");
			this.drawButton(graphics, x, y, w, 22, this.fit(label, w - 8),
					this.showRoleOverlay, inside(mouseX, mouseY, x, y, w, 22), false);
		}

		int footerY = this.height - 18;
		graphics.drawString(this.font, "by ", 12, footerY, DIM, false);
		int authorX = 12 + this.font.width("by ");
		graphics.drawString(this.font, "FishishOuO", authorX, footerY, PINK, false);
	}

	private void renderEditor(GuiGraphics graphics, int mouseX, int mouseY) {
		if (this.tab != TAB_EDITOR) {
			return;
		}
		this.ensureEditor();
		graphics.drawString(this.font, this.text("waterfall.ui.materials"), this.contentX, 12, PINK, false);
		graphics.drawString(this.font, this.fit(this.text("waterfall.ui.editor.legend"), this.contentWidth),
				this.contentX, 26, DIM, false);

		if (this.session == null) {
			int centerX = this.contentX + this.contentWidth / 2;
			int centerY = 46 + Math.max(8, (this.height - 96 - 46) / 2);
			Component message;
			if (this.minecraft.player == null) {
				message = Component.translatable("waterfall.ui.editor.no_player");
			} else if (this.unsupported) {
				message = Component.translatable("waterfall.ui.editor.unsupported");
			} else {
				message = Component.translatable("waterfall.ui.editor.loading");
			}
			graphics.drawCenteredString(this.font, message, centerX, centerY, DIM);
		} else {
			this.renderPreview(graphics, mouseX, mouseY);
		}

		for (int i = 0; i < 6; i++) {
			boolean undoDisabled = i == 5 && (this.session == null || !this.session.canUndo());
			this.drawButton(graphics, this.toolX[i], this.toolY[i], this.toolWidth, 18,
					this.text(TOOL_KEYS[i]), i < 5 && this.tool == i,
					inside(mouseX, mouseY, this.toolX[i], this.toolY[i], this.toolWidth, 18), undoDisabled);
		}
		this.drawButton(graphics, this.saveX, this.saveY, this.saveWidth, 18,
				this.text("waterfall.ui.save"), false,
				inside(mouseX, mouseY, this.saveX, this.saveY, this.saveWidth, 18), this.session == null);
		this.drawButton(graphics, this.resetX, this.resetY, this.resetWidth, 18,
				this.text("waterfall.ui.reset"), false,
				inside(mouseX, mouseY, this.resetX, this.resetY, this.resetWidth, 18), this.session == null);
		this.renderBottomStatus(graphics);
	}

	private void renderPreview(GuiGraphics graphics, int mouseX, int mouseY) {
		if (this.session == null) {
			return;
		}
		int textureWidth = this.session.width();
		int textureHeight = this.session.height();
		int availableTop = 46;
		int availableBottom = this.height - 96;
		int availableWidth = Math.max(1, this.contentWidth - 8);
		int availableHeight = Math.max(1, availableBottom - availableTop);
		float scale = Math.min(availableWidth / (float) textureWidth,
				availableHeight / (float) textureHeight);
		scale = Math.min(scale, 8.0F);
		if (scale >= 1.0F) {
			scale = Math.max(1.0F, (float) Math.floor(scale));
		}
		scale = Math.max(scale, 0.25F);
		this.previewScale = scale;
		this.previewTextureWidth = textureWidth;
		this.previewTextureHeight = textureHeight;
		this.previewWidth = Math.max(1, Math.round(textureWidth * scale));
		this.previewHeight = Math.max(1, Math.round(textureHeight * scale));
		this.previewX = this.contentX + (this.contentWidth - this.previewWidth) / 2;
		this.previewY = availableTop + (availableHeight - this.previewHeight) / 2;

		graphics.fill(this.previewX - 2, this.previewY - 2,
				this.previewX + this.previewWidth + 2, this.previewY + this.previewHeight + 2, 0xFF2A2F39);
		this.refreshOverlay(false);
		ResourceLocation displayed = this.showRoleOverlay ? this.overlayId : this.previewId;
		if (displayed != null) {
			graphics.blit(displayed, this.previewX, this.previewY, this.previewWidth, this.previewHeight,
					0.0F, 0.0F, textureWidth, textureHeight,
					textureWidth, textureHeight);
		}
		PixelPosition hovered = this.pixelAt(mouseX, mouseY);
		if (hovered != null) {
			int index = hovered.y * this.session.width() + hovered.x;
			int color = this.session.classification().paintable(index) ? WHITE : 0xFFFF6B6B;
			int cellX = this.previewX + Math.round(hovered.x * this.previewWidth
					/ (float) this.previewTextureWidth);
			int cellY = this.previewY + Math.round(hovered.y * this.previewHeight
					/ (float) this.previewTextureHeight);
			int cellWidth = Math.max(1, Math.round(this.previewWidth / (float) this.previewTextureWidth));
			int cellHeight = Math.max(1, Math.round(this.previewHeight / (float) this.previewTextureHeight));
			graphics.fill(cellX, cellY, cellX + cellWidth, cellY + 1, color);
			graphics.fill(cellX, cellY + cellHeight - 1, cellX + cellWidth, cellY + cellHeight, color);
			graphics.fill(cellX, cellY, cellX + 1, cellY + cellHeight, color);
			graphics.fill(cellX + cellWidth - 1, cellY, cellX + cellWidth, cellY + cellHeight, color);
		}
	}

	private void renderBottomStatus(GuiGraphics graphics) {
		String message = null;
		int color = GREY;
		long now = System.currentTimeMillis();
		if (!this.toast.isEmpty() && now - this.toastAt < 3000L) {
			message = this.toast;
			color = YELLOW;
		} else if (this.session != null) {
			if (this.session.outdated()) {
				message = this.text("waterfall.ui.editor.outdated");
				color = YELLOW;
			} else if (this.session.dirty()) {
				message = this.text("waterfall.ui.editor.dirty");
				color = YELLOW;
			} else {
				message = this.text("waterfall.ui.editor.ready");
				color = GREY;
			}
		}
		if (message != null) {
			graphics.drawString(this.font, this.fit(message, this.contentWidth), this.contentX,
					this.height - 15, color, false);
		}
	}

	private void renderSettings(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.drawString(this.font, this.text("waterfall.ui.settings"), this.contentX, 12, PINK, false);
		graphics.drawString(this.font, this.fit(this.text("waterfall.ui.settings.subtitle"), this.contentWidth),
				this.contentX, 26, DIM, false);

		for (int row = 0; row < 6; row++) {
			int y = this.settingsTop + row * this.settingsRowHeight;
			int buttonY = y + (this.settingsRowHeight - 16) / 2;
			int labelY = y + (this.settingsRowHeight - 8) / 2;
			if (row < 3) {
				String key = switch (row) {
					case 0 -> "waterfall.ui.setting.enabled";
					case 1 -> "waterfall.ui.setting.droplets";
					default -> "waterfall.ui.setting.particles";
				};
				boolean value = switch (row) {
					case 0 -> WaterfallClientConfig.enabled;
					case 1 -> WaterfallClientConfig.droplets;
					default -> WaterfallClientConfig.particles;
				};
				graphics.drawString(this.font, this.fit(this.text(key), this.contentWidth - 68),
						this.contentX, labelY, WHITE, false);
				int x = this.contentX + this.contentWidth - 58;
				this.drawButton(graphics, x, buttonY, 58, 16,
						this.text(value ? "waterfall.ui.on" : "waterfall.ui.off"), value,
						inside(mouseX, mouseY, x, buttonY, 58, 16), false);
			} else if (row < 6) {
				int value = switch (row) {
					case 3 -> WaterfallClientConfig.clothesDarkeningPercent;
					case 4 -> WaterfallClientConfig.hairDarkeningPercent;
					default -> WaterfallClientConfig.skinDarkeningPercent;
				};
				String key = switch (row) {
					case 3 -> "waterfall.ui.setting.clothes";
					case 4 -> "waterfall.ui.setting.hair";
					default -> "waterfall.ui.setting.skin";
				};
				graphics.drawString(this.font,
						this.fit(Component.translatable(key, value).getString(), this.contentWidth - 78),
						this.contentX, labelY, WHITE, false);
				int minusX = this.contentX + this.contentWidth - 72;
				int plusX = this.contentX + this.contentWidth - 30;
				this.drawButton(graphics, minusX, buttonY, 18, 16, "-", false,
						inside(mouseX, mouseY, minusX, buttonY, 18, 16), false);
				this.drawButton(graphics, plusX, buttonY, 18, 16, "+", false,
						inside(mouseX, mouseY, plusX, buttonY, 18, 16), false);
			}
		}
		int noteY = this.settingsTop + 6 * this.settingsRowHeight
				+ (this.settingsRowHeight - 8) / 2;
		graphics.drawString(this.font,
				this.fit(this.text("waterfall.ui.settings.note"), this.contentWidth),
				this.contentX, noteY, DIM, false);
	}

	private void ensureEditor() {
		if (this.session != null || this.unsupported) {
			return;
		}
		if (this.minecraft == null || this.minecraft.player == null) {
			return;
		}
		long now = System.currentTimeMillis();
		if (now - this.lastLoadAttempt < 1000L) {
			return;
		}
		this.lastLoadAttempt = now;
		PlayerSkin skin = this.minecraft.player.getSkin();
		NativeImage source = SkinImages.load(skin);
		if (source == null) {
			return;
		}
		SkinClassification classification = SkinClassification.create(source, skin.model());
		if (classification == null) {
			source.close();
			this.unsupported = true;
			return;
		}
		SkinEditSession loaded = new SkinEditSession(source, classification,
				ClientSkinTags.get(this.minecraft.player.getUUID()));
		try {
			this.releaseEditorTextures();
			TextureManager textureManager = this.minecraft.getTextureManager();
			this.previewId = Waterfall.id("ui/preview");
			this.overlayId = Waterfall.id("ui/overlay");
			this.overlayTexture = new DynamicTexture(loaded.buildDisplayImage());
			textureManager.register(this.previewId, new DynamicTexture(loaded.previewImage()));
			textureManager.register(this.overlayId, this.overlayTexture);
			this.session = loaded;
			this.overlayDirty = false;
			this.lastOverlayBuild = now;
		} catch (RuntimeException exception) {
			Waterfall.LOGGER.warn("Could not create skin editor textures", exception);
			this.releaseEditorTextures();
			loaded.close();
		}
	}

	private void refreshOverlay(boolean force) {
		if (this.session == null || this.overlayTexture == null) {
			return;
		}
		long now = System.currentTimeMillis();
		if (!force && !this.overlayDirty) {
			return;
		}
		if (!force && now - this.lastOverlayBuild < 70L) {
			return;
		}
		this.overlayTexture.setPixels(this.session.buildDisplayImage());
		this.overlayTexture.upload();
		this.overlayDirty = false;
		this.lastOverlayBuild = now;
	}

	private void renderSidePreview(GuiGraphics graphics, int mouseX, int mouseY) {
		if (this.session == null || this.minecraft == null || this.minecraft.player == null) {
			return;
		}
		ResourceLocation previewTexture = this.showRoleOverlay ? this.overlayId : this.previewId;
		if (previewTexture == null) {
			return;
		}
		int panelTop = this.tab == TAB_EDITOR ? 174 : 144;
		int panelBottom = this.height - 28;
		int panelLeft = 10;
		int panelRight = this.leftWidth - 10;
		if (panelBottom - panelTop < 58 || panelRight - panelLeft < 64) {
			return;
		}
		graphics.fill(panelLeft, panelTop, panelRight, panelBottom, 0xFF121821);
		graphics.fill(panelLeft, panelTop, panelRight, panelTop + 1, 0xFF2A3342);
		String label = this.fit(this.text("waterfall.ui.editor.preview3d"), panelRight - panelLeft - 8);
		graphics.drawString(this.font, label, panelLeft + 4, panelTop + 4, DIM, false);

		int boxTop = panelTop + 14;
		int boxBottom = panelBottom - 3;
		int boxLeft = panelLeft + 3;
		int boxRight = panelRight - 3;
		int boxHeight = boxBottom - boxTop;
		int boxWidth = boxRight - boxLeft;
		if (boxHeight < 24 || boxWidth < 30) {
			return;
		}
		int scale = Math.min(100, Math.max(14, Math.round(boxHeight * 0.42F)));
		scale = Math.min(scale, Math.max(14, boxWidth));
		this.refreshOverlay(false);
		SkinEditorPreview.begin(previewTexture);
		try {
			InventoryScreen.renderEntityInInventoryFollowsMouse(graphics,
					boxLeft, boxTop, boxRight, boxBottom, scale, 0.0625F,
					mouseX, mouseY, this.minecraft.player);
		} finally {
			SkinEditorPreview.end();
		}
	}

	private void releaseEditorTextures() {
		if (this.minecraft != null) {
			TextureManager textureManager = this.minecraft.getTextureManager();
			if (this.previewId != null) {
				if (textureManager.getTexture(this.previewId) != null) {
					textureManager.release(this.previewId);
				}
				this.previewId = null;
			}
			if (this.overlayId != null) {
				if (textureManager.getTexture(this.overlayId) != null) {
					textureManager.release(this.overlayId);
				}
				this.overlayId = null;
			}
		}
		this.overlayTexture = null;
	}

	private void closeEditorSession() {
		this.releaseEditorTextures();
		if (this.session != null) {
			this.session.close();
			this.session = null;
		}
	}

	public void setToast(String message) {
		this.toast = message;
		this.toastAt = System.currentTimeMillis();
	}

	private void toast(String key) {
		this.setToast(this.text(key));
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		this.layout();
		if (button == 0) {
			for (int i = 0; i < 2; i++) {
				int x = 10;
				int y = 80 + i * 30;
				int w = this.leftWidth - 20;
				if (inside(mouseX, mouseY, x, y, w, 22)) {
					int selected = i == 0 ? TAB_EDITOR : TAB_SETTINGS;
					if (this.tab != selected) {
						this.tab = selected;
						if (selected == TAB_EDITOR) {
							this.ensureEditor();
						}
					}
					return true;
				}
			}
		}
		if (button == 0 && this.tab == TAB_EDITOR
				&& inside(mouseX, mouseY, 10, 146, this.leftWidth - 20, 22)) {
			this.showRoleOverlay = !this.showRoleOverlay;
			return true;
		}
		if (this.tab == TAB_EDITOR) {
			this.ensureEditor();
			for (int i = 0; i < 6; i++) {
				if (inside(mouseX, mouseY, this.toolX[i], this.toolY[i], this.toolWidth, 18)) {
					if (i == 5) {
						if (this.session != null) {
							if (this.session.undo()) {
								this.overlayDirty = true;
							} else {
								this.toast("waterfall.ui.msg.undo_none");
							}
						}
					} else {
						this.tool = (byte) i;
					}
					return true;
				}
			}
			if (inside(mouseX, mouseY, this.saveX, this.saveY, this.saveWidth, 18)) {
				this.trySave();
				return true;
			}
			if (inside(mouseX, mouseY, this.resetX, this.resetY, this.resetWidth, 18)) {
				if (this.session == null) {
					this.toast("waterfall.ui.editor.no_player");
				} else if (this.session.resetAll()) {
					this.overlayDirty = true;
				} else {
					this.toast("waterfall.ui.msg.reset_none");
				}
				return true;
			}
			if (this.session != null && (button == 0 || button == 1)) {
				PixelPosition pixel = this.pixelAt(mouseX, mouseY);
				if (pixel != null) {
					int index = pixel.y * this.session.width() + pixel.x;
					if (!this.session.classification().paintable(index)) {
						this.toast("waterfall.ui.msg.transparent");
						return true;
					}
					this.brushRole = button == 1 ? 0 : this.tool;
					this.session.beginStroke();
					this.session.paint(pixel.x, pixel.y, this.brushRole);
					this.painting = true;
					this.lastPixelX = pixel.x;
					this.lastPixelY = pixel.y;
					this.overlayDirty = true;
					return true;
				}
			}
		} else if (button == 0) {
			for (int row = 0; row < 6; row++) {
				int y = this.settingsTop + row * this.settingsRowHeight;
				int buttonY = y + (this.settingsRowHeight - 16) / 2;
				if (row < 3) {
					int x = this.contentX + this.contentWidth - 58;
					if (inside(mouseX, mouseY, x, buttonY, 58, 16)) {
						switch (row) {
							case 0 -> WaterfallClientConfig.enabled = !WaterfallClientConfig.enabled;
							case 1 -> WaterfallClientConfig.droplets = !WaterfallClientConfig.droplets;
							default -> WaterfallClientConfig.particles = !WaterfallClientConfig.particles;
						}
						WaterfallClientConfig.save();
						return true;
					}
				} else if (row < 6) {
					int minusX = this.contentX + this.contentWidth - 72;
					int plusX = this.contentX + this.contentWidth - 30;
					int delta = 0;
					if (inside(mouseX, mouseY, minusX, buttonY, 18, 16)) {
						delta = -5;
					} else if (inside(mouseX, mouseY, plusX, buttonY, 18, 16)) {
						delta = 5;
					}
					if (delta != 0) {
						switch (row) {
							case 3 -> WaterfallClientConfig.clothesDarkeningPercent = clamp(
									WaterfallClientConfig.clothesDarkeningPercent + delta, 0,
									WaterfallClientConfig.CLOTHES_MAX);
							case 4 -> WaterfallClientConfig.hairDarkeningPercent = clamp(
									WaterfallClientConfig.hairDarkeningPercent + delta, 0,
									WaterfallClientConfig.HAIR_MAX);
							default -> WaterfallClientConfig.skinDarkeningPercent = clamp(
									WaterfallClientConfig.skinDarkeningPercent + delta, 0,
									WaterfallClientConfig.SKIN_MAX);
						}
						WaterfallClientConfig.save();
						return true;
					}
				}
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
		if (this.tab == TAB_EDITOR && this.painting && this.session != null) {
			PixelPosition pixel = this.pixelAt(mouseX, mouseY);
			if (pixel != null) {
				if (this.session.paintLine(this.lastPixelX, this.lastPixelY, pixel.x, pixel.y, this.brushRole)) {
					this.overlayDirty = true;
				}
				this.lastPixelX = pixel.x;
				this.lastPixelY = pixel.y;
			}
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (this.painting) {
			this.painting = false;
			if (this.tab == TAB_EDITOR) {
				this.refreshOverlay(true);
			}
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	private void trySave() {
		if (this.session == null) {
			this.toast("waterfall.ui.msg.no_server");
			return;
		}
		ClientSkinTags.SaveResult result = ClientSkinTags.save(this.session.overrides(),
				this.session.width(), this.session.height(), this.session.skinHash());
		switch (result) {
			case OK -> {
				this.session.markSent();
				this.toast("waterfall.ui.msg.saved");
			}
			case TOO_MANY -> this.toast("waterfall.ui.msg.too_many");
			case NO_SERVER -> this.toast("waterfall.ui.msg.no_server");
			case INVALID -> this.toast("waterfall.ui.msg.invalid");
		}
	}

	@Override
	public void onClose() {
		this.closeEditorSession();
		this.minecraft.setScreen(this.parent);
	}

	private PixelPosition pixelAt(double mouseX, double mouseY) {
		if (this.session == null || this.previewWidth <= 0 || this.previewHeight <= 0
				|| !inside(mouseX, mouseY, this.previewX, this.previewY, this.previewWidth, this.previewHeight)) {
			return null;
		}
		int x = (int) Math.floor((mouseX - this.previewX) * this.session.width() / this.previewWidth);
		int y = (int) Math.floor((mouseY - this.previewY) * this.session.height() / this.previewHeight);
		x = Math.max(0, Math.min(this.session.width() - 1, x));
		y = Math.max(0, Math.min(this.session.height() - 1, y));
		return new PixelPosition(x, y);
	}

	private void drawButton(GuiGraphics graphics, int x, int y, int width, int height, String label,
							boolean active, boolean hovered, boolean disabled) {
		int fill;
		if (disabled) {
			fill = 0xFF1C2129;
		} else if (active) {
			fill = ACCENT;
		} else if (hovered) {
			fill = 0xFF2C3340;
		} else {
			fill = 0xFF232833;
		}
		graphics.fill(x, y, x + width, y + height, fill);
		graphics.fill(x, y, x + width, y + 1, active ? 0xFF6AA7E8 : 0xFF3D4450);
		String text = this.fit(label, width - 4);
		graphics.drawString(this.font, text, x + Math.max(1, (width - this.font.width(text)) / 2),
				y + (height - 8) / 2, disabled ? DIM : WHITE, false);
	}

	private String fit(String text, int availableWidth) {
		if (availableWidth <= 0) {
			return "";
		}
		if (this.font.width(text) <= availableWidth) {
			return text;
		}
		String suffix = "...";
		int room = availableWidth - this.font.width(suffix);
		if (room <= 0) {
			return "";
		}
		int length = text.length();
		while (length > 0 && this.font.width(text.substring(0, length)) > room) {
			length--;
		}
		return text.substring(0, length) + suffix;
	}

	private String text(String key) {
		return Component.translatable(key).getString();
	}

	private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}

	private record PixelPosition(int x, int y) {
	}
}

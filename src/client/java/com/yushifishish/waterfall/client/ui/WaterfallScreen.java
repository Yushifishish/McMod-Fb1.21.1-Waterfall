package com.yushifishish.waterfall.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.yushifishish.waterfall.Waterfall;
import com.yushifishish.waterfall.body.BodyPart;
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
	private static final int PART_GAP = 8;
	private static final int PART_VIEW_TOP = 56;
	private static final String[] TOOL_KEYS = {
			"waterfall.ui.tool.auto",
			"waterfall.ui.tool.clothes",
			"waterfall.ui.tool.hair",
			"waterfall.ui.tool.skin",
			"waterfall.ui.tool.exclude",
			"waterfall.ui.tool.undo"
	};
	private static final BodyPart[] PART_ORDER = {
			BodyPart.HEAD, BodyPart.TORSO, BodyPart.LEFT_ARM,
			BodyPart.RIGHT_ARM, BodyPart.LEFT_LEG, BodyPart.RIGHT_LEG
	};
	private static final String[] PART_KEYS = {
			"waterfall.ui.part.head",
			"waterfall.ui.part.torso",
			"waterfall.ui.part.left_arm",
			"waterfall.ui.part.right_arm",
			"waterfall.ui.part.left_leg",
			"waterfall.ui.part.right_leg"
	};

	private final Screen parent;
	private int tab;

	private int leftWidth;
	private int contentX;
	private int contentWidth;
	private int toolWidth;
	private final int[] toolX = new int[6];
	private final int[] toolY = new int[6];
	private final int[] partTabX = new int[6];
	private int partTabY;
	private int partTabWidth;
	private int partTabHeight;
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
	private BodyPart selectedPart = BodyPart.HEAD;
	private PartView partView;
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
		this.partTabY = 26;
		this.partTabHeight = 16;
		this.partTabWidth = Math.max(1, (this.contentWidth - 15) / 6);
		for (int i = 0; i < 6; i++) {
			this.partTabX[i] = this.contentX + i * (this.partTabWidth + 3);
		}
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
		String title = this.text("waterfall.ui.materials");
		graphics.drawString(this.font, title, this.contentX, 12, PINK, false);
		String legend = this.text("waterfall.ui.editor.legendShort");
		int legendRoom = this.contentWidth - this.font.width(title) - 8;
		if (legendRoom > 0) {
			graphics.drawString(this.font, this.fit(legend, legendRoom),
					this.contentX + this.contentWidth - Math.min(this.font.width(legend), legendRoom),
					12, DIM, false);
		}
		for (int i = 0; i < 6; i++) {
			this.drawButton(graphics, this.partTabX[i], this.partTabY, this.partTabWidth,
					this.partTabHeight, this.text(PART_KEYS[i]), PART_ORDER[i] == this.selectedPart,
					inside(mouseX, mouseY, this.partTabX[i], this.partTabY,
							this.partTabWidth, this.partTabHeight), false);
		}

		if (this.session == null) {
			int centerX = this.contentX + this.contentWidth / 2;
			int centerY = 56 + Math.max(8, (this.height - 96 - 56) / 2);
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
			this.partView = null;
			return;
		}
		PartView view = this.computePartView();
		this.partView = view;
		if (view == null) {
			return;
		}
		int halfWidth = (this.contentWidth - PART_GAP) / 2;
		int leftCenter = this.contentX + halfWidth / 2;
		int rightCenter = this.contentX + halfWidth + PART_GAP + halfWidth / 2;
		String partName = this.text(PART_KEYS[this.partIndex(this.selectedPart)]);
		String originalTitle = partName + " · " + this.text("waterfall.ui.editor.original");
		String paintedTitle = partName + " · " + this.text("waterfall.ui.editor.painted");
		graphics.drawCenteredString(this.font, this.fit(originalTitle, halfWidth),
				leftCenter, 45, WHITE);
		graphics.drawCenteredString(this.font, this.fit(paintedTitle, halfWidth),
				rightCenter, 45, PINK);

		this.fillPartPanel(graphics, view.leftX(), view);
		this.fillPartPanel(graphics, view.rightX(), view);
		this.refreshOverlay(false);
		this.drawPartTexture(graphics, this.previewId, view, view.leftX());
		this.drawPartTexture(graphics, this.showRoleOverlay ? this.overlayId : this.previewId,
				view, view.rightX());
		PartPixel hovered = this.partPixelAt(mouseX, mouseY);
		if (hovered != null) {
			int index = hovered.y() * this.session.width() + hovered.x();
			int color = this.session.classification().paintable(index) ? WHITE : 0xFFFF6B6B;
			this.drawPartCellOutline(graphics, view, view.leftX(), hovered, color);
			this.drawPartCellOutline(graphics, view, view.rightX(), hovered, color);
		}
	}

	private PartView computePartView() {
		if (this.session == null) {
			return null;
		}
		int factor = this.session.width() / 64;
		PartRegions regions = this.partRegions(this.selectedPart);
		int srcBaseX = regions.baseX() * factor;
		int srcBaseY = regions.baseY() * factor;
		int srcWidth = regions.baseW() * factor;
		int srcBaseHeight = regions.baseH() * factor;
		if (srcBaseX < 0 || srcBaseY < 0 || srcWidth <= 0 || srcBaseHeight <= 0
				|| srcBaseX + srcWidth > this.session.width()
				|| srcBaseY + srcBaseHeight > this.session.height()) {
			return null;
		}
		int srcOuterX = regions.outerX() * factor;
		int srcOuterY = regions.outerY() * factor;
		int srcOuterHeight = regions.outerH() * factor;
		boolean hasOuter = regions.outerW() > 0 && regions.outerH() > 0
				&& srcOuterX >= 0 && srcOuterY >= 0
				&& srcOuterX + srcWidth <= this.session.width()
				&& srcOuterY + srcOuterHeight <= this.session.height();

		int availableHeight = Math.max(1, this.height - 96 - PART_VIEW_TOP);
		int halfWidth = Math.max(1, (this.contentWidth - PART_GAP) / 2);
		int logicalHeight = srcBaseHeight + (hasOuter ? srcOuterHeight : 0);
		float scale = Math.min(halfWidth / (float) srcWidth,
				availableHeight / (float) logicalHeight);
		if (scale >= 1.0F) {
			scale = Math.max(1.0F, (float) Math.floor(scale));
		}
		scale = Math.max(scale, 0.25F);
		int panelWidth = Math.max(1, Math.round(srcWidth * scale));
		int baseHeight = Math.max(1, Math.round(srcBaseHeight * scale));
		int outerHeight = hasOuter ? Math.max(1, Math.round(srcOuterHeight * scale)) : 0;
		int panelHeight = baseHeight + outerHeight;
		int top = PART_VIEW_TOP + Math.max(0, (availableHeight - panelHeight) / 2);
		int leftX = this.contentX + Math.max(0, (halfWidth - panelWidth) / 2);
		int rightX = this.contentX + halfWidth + PART_GAP
				+ Math.max(0, (halfWidth - panelWidth) / 2);
		return new PartView(srcBaseX, srcBaseY, srcWidth, srcBaseHeight,
				srcOuterX, srcOuterY, srcOuterHeight, hasOuter,
				leftX, rightX, top, panelWidth, baseHeight, outerHeight);
	}

	private PartRegions partRegions(BodyPart part) {
		int factor = this.session.width() / 64;
		boolean legacy = this.session.height() == 32 * factor;
		BodyPart sourcePart = part;
		if (legacy && part == BodyPart.LEFT_ARM) {
			sourcePart = BodyPart.RIGHT_ARM;
		} else if (legacy && part == BodyPart.LEFT_LEG) {
			sourcePart = BodyPart.RIGHT_LEG;
		}
		return switch (sourcePart) {
			case HEAD -> new PartRegions(0, 0, 32, 16, 32, 0, 32, 16);
			case TORSO -> new PartRegions(16, 16, 24, 16, 16, 32, 24, 16);
			case RIGHT_ARM -> new PartRegions(40, 16, 16, 16, 40, 32, 16, 16);
			case LEFT_ARM -> new PartRegions(32, 48, 16, 16, 48, 48, 16, 16);
			case RIGHT_LEG -> new PartRegions(0, 16, 16, 16, 0, 32, 16, 16);
			case LEFT_LEG -> new PartRegions(16, 48, 16, 16, 0, 48, 16, 16);
		};
	}

	private void fillPartPanel(GuiGraphics graphics, int panelX, PartView view) {
		graphics.fill(panelX - 2, view.top() - 2,
				panelX + view.panelWidth() + 2,
				view.top() + view.panelHeight() + 2, 0xFF2A2F39);
		graphics.fill(panelX, view.top(), panelX + view.panelWidth(),
				view.top() + view.panelHeight(), 0xFF0B0E14);
	}

	private void drawPartTexture(GuiGraphics graphics, ResourceLocation texture,
								 PartView view, int panelX) {
		if (texture == null || this.session == null) {
			return;
		}
		int textureWidth = this.session.width();
		int textureHeight = this.session.height();
		graphics.blit(texture, panelX, view.top(), view.panelWidth(), view.baseHeight(),
				view.srcBaseX(), view.srcBaseY(), view.srcWidth(), view.srcBaseHeight(),
				textureWidth, textureHeight);
		if (view.hasOuter()) {
			graphics.blit(texture, panelX, view.top() + view.baseHeight(),
					view.panelWidth(), view.outerHeight(),
					view.srcOuterX(), view.srcOuterY(), view.srcWidth(), view.srcOuterHeight(),
					textureWidth, textureHeight);
		}
	}

	private void drawPartCellOutline(GuiGraphics graphics, PartView view, int panelX,
									 PartPixel pixel, int color) {
		int srcX = pixel.outer() ? view.srcOuterX() : view.srcBaseX();
		int srcY = pixel.outer() ? view.srcOuterY() : view.srcBaseY();
		int displayHeight = pixel.outer() ? view.outerHeight() : view.baseHeight();
		int displayTop = view.top() + (pixel.outer() ? view.baseHeight() : 0);
		int cellX = panelX + (int) Math.floor((pixel.x() - srcX)
				* (float) view.panelWidth() / view.srcWidth());
		int cellY = displayTop + (int) Math.floor((pixel.y() - srcY)
				* (float) displayHeight / (pixel.outer() ? view.srcOuterHeight() : view.srcBaseHeight()));
		int cellWidth = Math.max(1, Math.round(view.panelWidth() / (float) view.srcWidth()));
		int cellHeight = Math.max(1, Math.round(displayHeight
				/ (float) (pixel.outer() ? view.srcOuterHeight() : view.srcBaseHeight())));
		graphics.fill(cellX, cellY, cellX + cellWidth, cellY + 1, color);
		graphics.fill(cellX, cellY + cellHeight - 1, cellX + cellWidth, cellY + cellHeight, color);
		graphics.fill(cellX, cellY, cellX + 1, cellY + cellHeight, color);
		graphics.fill(cellX + cellWidth - 1, cellY, cellX + cellWidth, cellY + cellHeight, color);
	}

	private String partLabel(BodyPart part) {
		return this.text(PART_KEYS[this.partIndex(part)]);
	}

	private int partIndex(BodyPart part) {
		for (int i = 0; i < PART_ORDER.length; i++) {
			if (PART_ORDER[i] == part) {
				return i;
			}
		}
		return 0;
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
		String label = this.text("waterfall.ui.editor.preview3d");
		if (this.tab == TAB_EDITOR) {
			label = label + " · " + this.partLabel(this.selectedPart);
		}
		label = this.fit(label, panelRight - panelLeft - 8);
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
				if (inside(mouseX, mouseY, this.partTabX[i], this.partTabY,
						this.partTabWidth, this.partTabHeight)) {
					this.selectedPart = PART_ORDER[i];
					return true;
				}
			}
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
				PartPixel pixel = this.partPixelAt(mouseX, mouseY);
				if (pixel != null) {
					if (!pixel.painted()) {
						this.toast("waterfall.ui.msg.paint_right");
						return true;
					}
					int index = pixel.y() * this.session.width() + pixel.x();
					if (!this.session.classification().paintable(index)) {
						this.toast("waterfall.ui.msg.transparent");
						return true;
					}
					this.brushRole = button == 1 ? 0 : this.tool;
					this.session.beginStroke();
					this.session.paint(pixel.x(), pixel.y(), this.brushRole);
					this.painting = true;
					this.lastPixelX = pixel.x();
					this.lastPixelY = pixel.y();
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
			PartPixel pixel = this.partPixelAt(mouseX, mouseY);
			if (pixel != null && pixel.painted()) {
				if (this.session.paintLine(this.lastPixelX, this.lastPixelY,
						pixel.x(), pixel.y(), this.brushRole)) {
					this.overlayDirty = true;
				}
				this.lastPixelX = pixel.x();
				this.lastPixelY = pixel.y();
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

	private PartPixel partPixelAt(double mouseX, double mouseY) {
		PartView view = this.partView;
		if (this.session == null || view == null) {
			return null;
		}
		int panelX;
		boolean painted;
		if (inside(mouseX, mouseY, view.leftX(), view.top(),
				view.panelWidth(), view.panelHeight())) {
			panelX = view.leftX();
			painted = false;
		} else if (inside(mouseX, mouseY, view.rightX(), view.top(),
				view.panelWidth(), view.panelHeight())) {
			panelX = view.rightX();
			painted = true;
		} else {
			return null;
		}
		double relativeY = mouseY - view.top();
		boolean outer;
		int srcX;
		int srcY;
		if (relativeY < view.baseHeight()) {
			outer = false;
			srcX = view.srcBaseX() + (int) Math.floor((mouseX - panelX)
					* view.srcWidth() / view.panelWidth());
			srcY = view.srcBaseY() + (int) Math.floor(relativeY
					* view.srcBaseHeight() / view.baseHeight());
		} else if (view.hasOuter() && relativeY < view.baseHeight() + view.outerHeight()) {
			outer = true;
			srcX = view.srcOuterX() + (int) Math.floor((mouseX - panelX)
					* view.srcWidth() / view.panelWidth());
			srcY = view.srcOuterY() + (int) Math.floor((relativeY - view.baseHeight())
					* view.srcOuterHeight() / view.outerHeight());
		} else {
			return null;
		}
		srcX = Math.max(0, Math.min(this.session.width() - 1, srcX));
		srcY = Math.max(0, Math.min(this.session.height() - 1, srcY));
		return new PartPixel(srcX, srcY, outer, painted);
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

	private record PartRegions(int baseX, int baseY, int baseW, int baseH,
							   int outerX, int outerY, int outerW, int outerH) {
	}

	private record PartView(int srcBaseX, int srcBaseY, int srcWidth, int srcBaseHeight,
							int srcOuterX, int srcOuterY, int srcOuterHeight, boolean hasOuter,
							int leftX, int rightX, int top, int panelWidth,
							int baseHeight, int outerHeight) {
		int panelHeight() {
			return this.baseHeight + this.outerHeight;
		}
	}

	private record PartPixel(int x, int y, boolean outer, boolean painted) {
	}
}

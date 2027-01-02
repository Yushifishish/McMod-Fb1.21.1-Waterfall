package com.yushifishish.waterfall.mixin;

import com.yushifishish.waterfall.client.editor.SkinEditorPreview;
import com.yushifishish.waterfall.client.skin.WetTextureManager;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.yushifishish.waterfall.client.skin.HandRenderContext;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
	@Inject(
			method = "getTextureLocation(Lnet/minecraft/client/player/AbstractClientPlayer;)Lnet/minecraft/resources/ResourceLocation;",
			at = @At("HEAD"),
			cancellable = true)
	private void waterfall$useWetTexture(AbstractClientPlayer player,
										 CallbackInfoReturnable<ResourceLocation> callback) {
		ResourceLocation preview = SkinEditorPreview.texture();
		if (preview != null) {
			callback.setReturnValue(preview);
			return;
		}
		ResourceLocation texture = WetTextureManager.textureFor(player.getUUID());
		if (texture != null) {
			WetTextureManager.logThirdPersonUse(player.getUUID());
			callback.setReturnValue(texture);
		}
	}

	@Inject(
			method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("HEAD"))
	private void waterfall$beginHandRender(PoseStack poseStack, MultiBufferSource buffer, int light,
											AbstractClientPlayer player, ModelPart arm, ModelPart sleeve,
											CallbackInfo callback) {
		HandRenderContext.enter(player.getUUID());
	}

	@Inject(
			method = "renderHand(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/model/geom/ModelPart;)V",
			at = @At("RETURN"))
	private void waterfall$endHandRender(PoseStack poseStack, MultiBufferSource buffer, int light,
										 AbstractClientPlayer player, ModelPart arm, ModelPart sleeve,
										 CallbackInfo callback) {
		HandRenderContext.exit();
	}
}

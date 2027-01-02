package com.yushifishish.waterfall.mixin;

import com.yushifishish.waterfall.client.skin.HandRenderContext;
import com.yushifishish.waterfall.client.skin.WetTextureManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@Inject(
			method = "getSkin()Lnet/minecraft/client/resources/PlayerSkin;",
			at = @At("RETURN"),
			cancellable = true)
	private void waterfall$useWetHandSkin(CallbackInfoReturnable<PlayerSkin> callback) {
		UUID uuid = HandRenderContext.player();
		if (uuid == null) {
			return;
		}
		ResourceLocation wetTexture = WetTextureManager.textureFor(uuid);
		PlayerSkin original = callback.getReturnValue();
		if (wetTexture == null || original == null) {
			return;
		}
		WetTextureManager.logFirstPersonUse(uuid);
		callback.setReturnValue(new PlayerSkin(wetTexture, original.textureUrl(),
				original.capeTexture(), original.elytraTexture(), original.model(), original.secure()));
	}
}

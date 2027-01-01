package com.yushifishish.waterfall.mixin;

import com.yushifishish.waterfall.client.skin.HandRenderContext;
import com.yushifishish.waterfall.client.skin.WetTextureManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@Shadow
	public abstract UUID getUUID();

	@Inject(
			method = "getSkin()Lnet/minecraft/client/resources/PlayerSkin;",
			at = @At("RETURN"),
			cancellable = true)
	private void waterfall$useWetHandSkin(CallbackInfoReturnable<PlayerSkin> callback) {
		if (!HandRenderContext.active()) {
			return;
		}
		ResourceLocation wetTexture = WetTextureManager.textureFor(this.getUUID());
		PlayerSkin original = callback.getReturnValue();
		if (wetTexture == null || original == null) {
			return;
		}
		callback.setReturnValue(new PlayerSkin(wetTexture, original.textureUrl(),
				original.capeTexture(), original.elytraTexture(), original.model(), original.secure()));
	}
}


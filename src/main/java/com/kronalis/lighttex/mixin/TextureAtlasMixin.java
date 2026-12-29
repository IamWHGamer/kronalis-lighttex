package com.kronalis.lighttex.mixin;

import com.kronalis.lighttex.LightTex;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureAtlas.class)
public class TextureAtlasMixin {
	@Shadow @Final private ResourceLocation location;

	@Inject(method = "upload", at = @At("TAIL"))
	private void kronalis$liberar(SpriteLoader.Preparations preparo, CallbackInfo ci) {
		LightTex.liberar(location, preparo.regions().values());
	}
}

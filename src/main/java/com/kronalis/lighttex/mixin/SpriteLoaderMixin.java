package com.kronalis.lighttex.mixin;

import com.kronalis.lighttex.LightTex;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;
import java.util.concurrent.Executor;

@Mixin(SpriteLoader.class)
public class SpriteLoaderMixin {
	@Shadow @Final private ResourceLocation location;
	@Shadow @Final private int maxSupportedTextureSize;

	@ModifyVariable(method = "stitch", at = @At("HEAD"), argsOnly = true)
	private List<SpriteContents> kronalis$encolher(List<SpriteContents> sprites, List<SpriteContents> original, int mip, Executor executor) {
		return LightTex.preparar(location, sprites, maxSupportedTextureSize, mip);
	}
}

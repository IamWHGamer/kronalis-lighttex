package com.kronalis.lighttex.mixin;

import com.kronalis.lighttex.LightTex;
import net.minecraft.client.renderer.texture.TextureContents;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TextureContents.class)
public class TextureContentsMixin {
	@Inject(method = "load", at = @At("RETURN"), cancellable = true)
	private static void kronalis$encolher(ResourceManager manager, ResourceLocation id, CallbackInfoReturnable<TextureContents> cir) {
		String p = id.getPath();
		// so entidades e a logo de abertura; armaduras sao lidas pixel a pixel por alguns shaders
		boolean logo = p.endsWith("gui/title/mojangstudios.png");
		if (!logo && (!p.startsWith("textures/entity/") || p.contains("armor") || p.contains("equipment"))) return;
		int limite = LightTex.limites(16384)[1];
		if (limite <= 0) return;
		TextureContents atual = cir.getReturnValue();
		NativeImage novo = LightTex.reduzir(atual.image(), logo ? Math.max(limite, 512) : limite);
		if (novo != atual.image()) cir.setReturnValue(new TextureContents(novo, atual.metadata()));
	}
}

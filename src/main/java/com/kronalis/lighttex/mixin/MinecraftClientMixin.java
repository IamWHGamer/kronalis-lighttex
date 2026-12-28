package com.kronalis.lighttex.mixin;

import com.kronalis.lighttex.LightTex;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftClientMixin {
	@Inject(method = "rollbackResourcePacks", at = @At("HEAD"))
	private void kronalis$registrar(Throwable erro, @org.spongepowered.asm.mixin.injection.Coerce Object contexto, CallbackInfo ci) {
		LightTex.falhou(erro);
	}
}

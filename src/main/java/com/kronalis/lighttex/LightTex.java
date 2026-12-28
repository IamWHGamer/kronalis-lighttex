package com.kronalis.lighttex;

import net.fabricmc.loader.api.FabricLoader;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.renderer.texture.Stitcher;
import net.minecraft.client.renderer.texture.StitcherException;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.kronalis.lighttex.mixin.SpriteContentsAccessor;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Reduz texturas grandes em memoria, na hora de carregar. O arquivo do pack nunca e alterado. */
public final class LightTex {
	public static final Logger LOG = LoggerFactory.getLogger("KronalisLightTex");
	private static final Path DIR = FabricLoader.getInstance().getConfigDir();
	private static final Path CONFIG = DIR.resolve("kronalis-lighttex.properties");
	private static final Path NIVEL = DIR.resolve("kronalis-lighttex.nivel");
	private static final Path RELATORIO = DIR.resolve("kronalis-lighttex-erro.txt");
	/** {limite dos sprites do atlas, limite das texturas de entidade}; 0 = sem mexer. */
	private static final int[][] NIVEIS = {{0, 0}, {128, 512}, {64, 256}, {32, 128}};

	private static int[] limites;

	public static synchronized int[] limites(int maxGpu) {
		if (limites != null) return limites;
		long mb = Runtime.getRuntime().maxMemory() / (1024 * 1024);
		int nivel = mb < 1600 || maxGpu <= 4096 ? 2 : mb < 2600 || maxGpu <= 8192 ? 1 : 0;
		nivel = Math.min(NIVEIS.length - 1, nivel + lerNivelExtra());
		int[] l = NIVEIS[nivel].clone();
		Properties p = new Properties();
		try {
			if (Files.exists(CONFIG)) {
				try (Reader r = Files.newBufferedReader(CONFIG)) { p.load(r); }
			} else {
				Files.writeString(CONFIG, "# auto = o mod escolhe; 0 = nao reduzir; ou um numero (32, 64, 128, 256, 512)\nlimite_sprite=auto\nlimite_entidade=auto\n");
			}
			l[0] = valor(p.getProperty("limite_sprite"), l[0]);
			l[1] = valor(p.getProperty("limite_entidade"), l[1]);
		} catch (IOException e) {
			LOG.warn("Nao deu para ler a configuracao", e);
		}
		LOG.info("Memoria {} MB, textura maxima da GPU {}: limite de sprite {}, de entidade {}", mb, maxGpu, l[0], l[1]);
		return limites = l;
	}

	private static int valor(String s, int auto) {
		if (s == null || s.trim().equalsIgnoreCase("auto")) return auto;
		try { return Math.max(0, Integer.parseInt(s.trim())); } catch (NumberFormatException e) { return auto; }
	}

	private static int lerNivelExtra() {
		try { return Integer.parseInt(Files.readString(NIVEL).trim()); } catch (Exception e) { return 0; }
	}

	/** Depois de uma falha: guarda o erro e aperta um nivel na proxima tentativa. */
	public static synchronized void falhou(Throwable erro) {
		try {
			Files.writeString(NIVEL, Integer.toString(Math.min(3, lerNivelExtra() + 1)));
			StringWriter s = new StringWriter();
			erro.printStackTrace(new PrintWriter(s));
			Runtime r = Runtime.getRuntime();
			Files.writeString(RELATORIO, "Falha ao carregar o pack\nMemoria maxima do Java: " + r.maxMemory() / 1048576 + " MB\n\n" + s, StandardCharsets.UTF_8);
		} catch (IOException e) {
			LOG.warn("Nao deu para gravar o relatorio", e);
		}
		limites = null;
	}

	/** Copia reduzida pela metade ate o maior lado do quadro caber no limite; null se nao mudou. */
	private static int fator(int larg, int alt, int quadroL, int quadroA, int limite) {
		int f = 1;
		while (limite > 0 && Math.max(quadroL, quadroA) / f > limite
				&& larg % (f * 2) == 0 && alt % (f * 2) == 0 && quadroL % (f * 2) == 0 && quadroA % (f * 2) == 0
				&& Math.min(quadroL, quadroA) / (f * 2) >= 16) f *= 2;
		return f;
	}

	private static NativeImage encolher(NativeImage img, int f) {
		NativeImage novo = new NativeImage(img.getWidth() / f, img.getHeight() / f, false);
		for (int y = 0; y < novo.getHeight(); y++)
			for (int x = 0; x < novo.getWidth(); x++) novo.setPixel(x, y, img.getPixel(x * f, y * f));
		return novo;
	}

	public static NativeImage reduzir(NativeImage img, int limite) {
		int f = fator(img.getWidth(), img.getHeight(), img.getWidth(), img.getHeight(), limite);
		if (f == 1 || img.format() != NativeImage.Format.RGBA) return img;
		NativeImage novo = encolher(img, f);
		img.close();
		return novo;
	}

	private static SpriteContents reduzir(SpriteContents s, int limite) {
		NativeImage img = ((SpriteContentsAccessor) s).kronalis$image();
		int f = fator(img.getWidth(), img.getHeight(), s.width(), s.height(), limite);
		if (f == 1 || img.format() != NativeImage.Format.RGBA) return s;
		SpriteContents novo = new SpriteContents(s.name(), new FrameSize(s.width() / f, s.height() / f), encolher(img, f), s.metadata());
		s.close();
		return novo;
	}

	private static boolean cabe(List<SpriteContents> sprites, int max, int mip) {
		Stitcher<SpriteContents> t = new Stitcher<>(max, max, mip);
		sprites.forEach(t::registerSprite);
		try { t.stitch(); return true; } catch (StitcherException e) { return false; }
	}

	public static List<SpriteContents> preparar(ResourceLocation atlas, List<SpriteContents> sprites, int maxGpu, int mip) {
		// os sprites de menu usam medidas em pixels (nine slice), entao ficam como estao
		if (atlas.getPath().contains("gui")) return sprites;
		int limite = limites(maxGpu)[0];
		List<SpriteContents> lista = new ArrayList<>(sprites);
		if (limite > 0) lista.replaceAll(s -> reduzir(s, limite));
		// atlas estourando o tamanho da placa de video: aperta ate caber
		for (int l = limite > 0 ? limite / 2 : 256; l >= 16 && !cabe(lista, maxGpu, mip); l /= 2) {
			int alvo = l;
			LOG.warn("Atlas {} nao coube em {}; reduzindo sprites para {}", atlas, maxGpu, alvo);
			lista.replaceAll(s -> reduzir(s, alvo));
		}
		return lista;
	}
}

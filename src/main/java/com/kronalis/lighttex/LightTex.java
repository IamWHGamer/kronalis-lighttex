package com.kronalis.lighttex;

import net.minecraft.client.renderer.texture.SpriteTicker;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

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
	private static final Path NIVEL = DIR.resolve("kronalis-lighttex.nivel2");
	private static final Path RELATORIO = DIR.resolve("kronalis-lighttex-erro.txt");
	/** {limite dos sprites do atlas, limite das texturas de entidade}; 0 = sem mexer. */
	private static final int[][] NIVEIS = {{0, 0}, {256, 1024}, {128, 512}, {64, 256}, {32, 128}};

	private static int[] limites;

	public static synchronized int[] limites(int maxGpu) {
		if (limites != null) return limites;
		long mb = Runtime.getRuntime().maxMemory() / (1024 * 1024);
		// comeca sempre com as texturas originais; so reduz depois de uma falha real
		int nivel = Math.max(0, Math.min(NIVEIS.length - 1, lerNivelExtra()));
		int[] l = NIVEIS[nivel].clone();
		Properties p = new Properties();
		try {
			if (Files.exists(CONFIG)) {
				try (Reader r = Files.newBufferedReader(CONFIG)) { p.load(r); }
			} else {
				Files.writeString(CONFIG, "# auto = o mod escolhe; 0 = nao reduzir; ou um numero (32, 64, 128, 256, 512)\nlimite_sprite=auto\nlimite_entidade=auto\n# apaga da RAM a copia das texturas ja enviadas para a placa de video\nliberar_ram=true\n");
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
			Files.writeString(NIVEL, Integer.toString(Math.min(NIVEIS.length - 1, lerNivelExtra() + 1)));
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
		for (int l = limite > 0 ? limite / 2 : 1024; l >= 16 && !cabe(lista, maxGpu, mip); l /= 2) {
			int alvo = l;
			LOG.warn("Atlas {} nao coube em {}; reduzindo sprites para {}", atlas, maxGpu, alvo);
			lista.replaceAll(s -> reduzir(s, alvo));
		}
		return lista;
	}

	private static boolean liberarRam() {
		Properties p = new Properties();
		try (Reader r = Files.newBufferedReader(CONFIG)) { p.load(r); } catch (IOException e) { }
		return !p.getProperty("liberar_ram", "true").trim().equalsIgnoreCase("false");
	}

	/** Depois do envio para a placa de video, a copia na RAM das texturas paradas nao e mais lida pelo jogo. */
	public static void liberar(ResourceLocation atlas, Iterable<TextureAtlasSprite> sprites) {
		if (!atlas.getPath().equals("textures/atlas/blocks.png") || !liberarRam()) return;
		long bytes = 0;
		for (TextureAtlasSprite sprite : sprites) {
			SpriteContents c = sprite.contents();
			SpriteTicker animado = c.createTicker();
			if (animado != null) {
				animado.close();
				continue;
			}
			for (NativeImage img : ((SpriteContentsAccessor) c).kronalis$mips())
				bytes += 4L * img.getWidth() * img.getHeight();
			c.close();
		}
		LOG.info("Liberados {} MB de RAM do atlas de blocos e itens", bytes / 1048576);
	}
}

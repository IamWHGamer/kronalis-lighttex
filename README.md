<div align="center">

<img src="docs/icone.png" width="128" alt="">

# Kronalis LightTex

**O pack do servidor também em PC fraco.**<br>
Texturas mais leves na memória, sem alterar o arquivo do pack.

![Minecraft](https://img.shields.io/badge/Minecraft-1.21.4-3c8527)
![loader](https://img.shields.io/badge/loader-Fabric-dbb68a)
![lado](https://img.shields.io/badge/lado-cliente-8b6cff)
![Java](https://img.shields.io/badge/Java-21-f89820)

[Recursos](#-features) · [Instalar](#-instalar--compilar) · [Ajustes](#%EF%B8%8F-ajustes)

</div>

> [!IMPORTANT]
> Versão 1.0.0: compila, mas ainda não foi testada dentro do jogo.

## ✨ Features
- Em PC com pouca memória ou placa limitada, carrega texturas grandes em resolução menor.
- Se o atlas não couber na placa de vídeo, reduz os maiores sprites até caber.
- Se o carregamento falhar, grava o motivo em `config/kronalis-lighttex-erro.txt` e reduz mais na próxima tentativa.
- Não altera o resource pack. Não resolve falha de download.

## 📦 Instalar / compilar
Coloque o jar da [release](../../releases/latest) na pasta `mods` (Fabric Loader 0.16+).
Para compilar: Java 21 e Gradle 8.11+, `gradle build`.

## ⚙️ Ajustes
`config/kronalis-lighttex.properties`: `limite_sprite` e `limite_entidade` (`auto`, `0` para não reduzir, ou um valor como 64 ou 256).
Para desfazer o aperto extra depois de falhas, apague `config/kronalis-lighttex.nivel`.

<div align="center"><sub>Feito por <a href="https://www.twitch.tv/its_ashiko">ItsAshiko</a></sub></div>

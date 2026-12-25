# Modern UI: Rewind (Minecraft 1.12.2)

An unofficial **Minecraft 1.12.2** port of [Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC) by BloCamLimb, providing two independent builds: a **Forge (Java 8)** edition and a full-framework **Cleanroom (Java 25 + Modern UI 3.13.0)** edition.

> **Client-side only** — safe to use on any vanilla or modded 1.12.2 server without installing it on the server.

## Editions & Requirements

Two separate JAR files are distributed for Minecraft 1.12.2. Install **only one** matching your mod loader:

| Edition | Artifact | Release Channel | Environment | Mod Dependencies |
|---|---|---|---|---|
| **Forge** | `modernui-forge-1.12.2-1.0.1.jar` | Release | Minecraft 1.12.2 Forge + **Java 8** | **[MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixinbooter) ≥ 8.0** (required) |
| **Cleanroom** | `modernui-cleanroom-1.12.2-1.0.1.jar` | Beta | **[Cleanroom Loader](https://github.com/CleanroomMC/Cleanroom) ≥ 0.7.0-alpha** (built on `0.7.14-alpha`) + **Java 25** | **None** (Cleanroom natively provides Mixin / MixinBooter compatibility; `modernui-core` and `Arc3D` are bundled in the JAR) |

> Note: Cleanroom 0.6.x uses GLFW, whereas Cleanroom 0.7.0+ migrated to SDL3. The Cleanroom edition strictly requires Cleanroom `0.7.0-alpha` or newer.

## Repository Structure

This repository contains two independent Gradle projects sharing code from `common/`:

| Directory | Description |
|---|---|
| `common/` | Shared Java 8 source code and resources (text layout, tooltips, blur, window modes, smooth scrolling, local music player, classic settings center, translations, and assets) |
| `forge/` | Standard Forge 1.12.2 build (Java 8 + LWJGL 2, ForgeDevEnv template, depends on MixinBooter 8.0+) |
| `cleanroom/` | Cleanroom 1.12.2 build (Java 25 + LWJGL 3 / SDL 3, bundles `modernui-core 3.13.0` + `Arc3D Granite`, full Material 3 Settings Center, and SDF Modern Text Engine) |
| `publish/` | Publishing assets (`logo.png` and CurseForge `description.md`) |

## Features

### Shared Features (Forge & Cleanroom)

| Feature | Description |
|---|---|
| Modern Text Engine | Replaces Minecraft's bitmap font with anti-aliased TrueType / OpenType fonts rasterized at actual display resolution; per-character fallback font chains (CJK, RTL/Arabic shaping), full `§` formatting codes (color, bold, italic, underline, strikethrough, obfuscated), and layout caching |
| Shaderpack Compatibility | White-RGB `RGBA8` glyph atlases and OpenGL shader state preservation for compatibility with OptiFine Shaders and Iris API shaderpacks |
| Color Emoji & Shortcodes | Bundled Google Noto Color Emoji (skin tones, ZWJ sequences, keycaps; flag emojis excluded) with Slack/Discord-style `:shortcode:` replacement in chat and grapheme-safe cursor/deletion handling |
| Modern Tooltips | Rounded frames, anti-aliased borders, and drop shadows; item rarity & title-color adaptive borders (preserving the default 4-color pastel gradient on common items) with optional border color cycling; centered titles, title dividers, smooth Up/Down arrow-key scrolling for tall tooltips, and optional vanilla rectangle fallback |
| Blurred & Animated Backgrounds | Two-pass Gaussian blur and 1-to-4-corner gradient fade-in backgrounds behind GUI screens, configurable blur blacklist, and radial blur toggle |
| Window Modes & Inactive Throttling | Normal, fullscreen, borderless fullscreen, borderless maximized, windowed, and borderless windowed modes (`F11` toggles borderless/normal; Cleanroom also supports bordered maximized); automatic FPS cap and smooth master volume reduction when unfocused or minimized |
| Quality of Life | Smooth scrolling for vanilla `GuiSlot` and Forge `GuiScrollingList`, 4x Zoom key (`C` by default, auto-disabled with OptiFine), customizable loading completion "Ding" sound & volume (with taskbar attention flash on Cleanroom), singleplayer inventory pause, `Ctrl+Z` / `Ctrl+Y` text field undo/redo, Unicode line breaking, full-range GUI Scale slider, and automatic extra font registration (`config/ModernUI/fonts` & `resourcepacks`) |
| Local Music Player | Plays `.ogg` (Ogg Vorbis) and `.wav` files from the `music/` folder with a 60-band spectrum visualizer, bass particles, seekable progress bar, volume control, and playlist |
| Settings Center (`Ctrl+K`) | Forge uses the native Classic Settings Center (with hover tooltips, right-click **Reset to Default**, and quick access to Forge's `GuiConfig`); Cleanroom defaults to the full Material 3 Settings Center (with an option to switch back to Classic) |

### Cleanroom Edition Exclusives

- **Full Modern UI 3.13.0 Framework (`modernui-core` + `Arc3D Granite`)**: Dedicated UI thread and offscreen rendering on OpenGL 3.3+, exposing `MuiModApi`, `MuiScreen`, `SimpleScreen`, `MenuScreen`, `MinecraftSurfaceView`, `ContainerDrawHelper`, `ContainerMenuView`, and global pre-key / render frame hooks for 1.12.2 addon mods.
- **Material 3 Settings Center**: Navigation rail (Home / Preferences / Advanced Options / Music), 5-tab Preferences center, hover tooltips on all options, right-click Reset to Default, 4-corner tooltip color picker, Preferred Font accordion with native SDL3 file dialog for `.ttf`/`.otf` fonts, and developer diagnostics.
- **Advanced Modern Text Engine (SDF + BitmapFont)**: GLSL SDF fill & stroke text shaders for crisp scaled/rotated 2D text and 3D world text (signs & nameplates), dynamic glyph atlases, vanilla `ascii.png` bitmap mixing modes (`IGNORE_ALL`, `KEEP_ASCII`, `KEEP_OTHER`, `KEEP_ALL`), and ICU4J line-breaking controls.

## Known Limitations

- **Flag Emojis**: Country flag emojis (~260 assets) are intentionally excluded to keep JAR size reasonable.
- **Forge Edition**: Due to Java 8 + LWJGL 2 constraints, `modernui-core`, SDF text shaders, bordered maximized window mode, and native OS file dialogs are exclusive to the Cleanroom edition.
- **Audio Formats**: The local music player supports `.ogg` and `.wav` (MP3 / FLAC are not supported).

## Building & Development Self-Tests

**JDK 25** is required to run Gradle (the Forge build's Java 8 compilation toolchain is provisioned automatically).

### Build Forge Edition
```bash
cd forge
./gradlew clean build
# Output: forge/build/libs/modernui-forge-1.12.2-1.0.1.jar
```

### Build Cleanroom Edition
```bash
cd cleanroom
./gradlew clean build
# Output: cleanroom/build/libs/modernui-cleanroom-1.12.2-1.0.1.jar (version derived from Git tag, e.g. 1.0.1-beta)
```

### Development Self-Tests
```bash
# Forge self-test (screenshots saved to forge/run/screenshots/)
cd forge
./gradlew runClient "-Pextra_jvm_args=-Dfml.coreMods.load=icyllis.modernui.mc.forge.ModernUIPlugin -Dmodernui.dev.selfTest=true"

# Cleanroom framework & text engine self-test (screenshots saved to cleanroom/run/client/screenshots/)
cd cleanroom
./gradlew runClient "-Pextra_jvm_args=-Dfml.coreMods.load=icyllis.modernui.mc.cleanroom.ModernUIPlugin -Dmodernui.dev.frameworkTest=true"
```

## License & Credits

- Licensed under **[LGPL-3.0-or-later](LICENSE)**. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).
- Unofficial Minecraft 1.12.2 port maintained by **Gvxwsur**, based on **[Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC)** and **[ModernUI / Arc3D](https://github.com/BloCamLimb/ModernUI)** by **BloCamLimb** (LGPL-3.0-or-later).
- Color emoji assets from **[Google Noto Emoji](https://github.com/googlefonts/noto-emoji)** under the Apache License 2.0; see [common/src/main/resources/assets/modernui/emoji/license.txt](common/src/main/resources/assets/modernui/emoji/license.txt).
- Bundled fonts (**Inter**, **Source Han Sans CN**, **JetBrains Mono**, **mui-i18n-compat**) under the **SIL Open Font License 1.1 (OFL-1.1)**; see [common/src/main/resources/assets/modernui/font/OFL.txt](common/src/main/resources/assets/modernui/font/OFL.txt) and [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).

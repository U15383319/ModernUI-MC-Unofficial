# Modern UI: Rewind (Minecraft 1.7.10)

An unofficial **Minecraft 1.7.10** port of [Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC) by BloCamLimb, built on the GTNH **GTNHGradle + UniMixins** toolchain and providing two independent builds: a universal **Forge (Java 8)** edition and a full-framework **LWJGL3ify 3.x (Java 21/25 + SDL3 + Modern UI 3.13.0)** edition.

> **Client-side only** — safe to use on any vanilla or modded 1.7.10 server without installing it on the server (and side-safe if accidentally placed in a dedicated server's `mods/` folder).

## Editions & Requirements

Two separate JAR files are distributed for Minecraft 1.7.10. Install **only one** matching your runtime:

| Edition | Artifact | Environment | Mod Dependencies |
|---|---|---|---|
| **Forge (Universal)** | `modernui-forge-1.7.10-<ver>.jar` | Classic Forge `10.13.4.1614` (**Java 8**) or GTNH / LWJGL3ify (**Java 17–25**) | **[UniMixins](https://github.com/LegacyModdingMC/UniMixins)** (required) |
| **LWJGL3ify (Full Framework)** | `modernui-lwjgl3ify-1.7.10-<ver>.jar` | Forge `10.13.4.1614` + **[LWJGL3ify 3.x](https://github.com/GTNewHorizons/lwjgl3ify)** (SDL3) + **Java 21 / 25** | **[UniMixins](https://github.com/LegacyModdingMC/UniMixins)** + **LWJGL3ify ≥ 3.0** (`modernui-core` and `Arc3D` are bundled in the JAR) |

> Note: The LWJGL3ify edition targets **LWJGL3ify 3.x (SDL3)** directly and does not support legacy LWJGL3ify 2.x (GLFW). All third-party mod integrations are optional with zero extra runtime dependencies.

## Repository Structure

This branch contains two independent GTNHGradle projects sharing code and compatibility mixins from `common/`:

| Directory | Description |
|---|---|
| `common/` | Shared Java 8 source code, resources, 13 Early Mixins, and 19 conditional Late Compatibility Mixins (text layout, tooltips, blur, window modes, smooth scrolling, local music player, Classic Settings Center, translations, and assets) |
| `forge/` | Universal Forge 1.7.10 build (Java 8 bytecode via Jabel, runs on both Java 8 Forge and LWJGL3ify, uses the Classic Settings Center) |
| `lwjgl3ify/` | LWJGL3ify 3.x build (native Java 21/25 + LWJGL 3 / SDL 3, bundles `modernui-core 3.13.0` + `Arc3D Granite`, full Material 3 Settings Center, SDF Modern Text Engine, and `MuiModApi`) |

## Features

### Shared Features (Forge & LWJGL3ify)

| Feature | Description |
|---|---|
| **Modern Text Engine** | Replaces Minecraft's bitmap font with anti-aliased TrueType / OpenType fonts rasterized at actual display resolution (with automatic crisp scaling for `glScalef` text); per-character fallback font chains (CJK, RTL/Arabic shaping), full `§` formatting codes, **Hodgepodge / GTNH 24-bit RGB (`§x`) and per-character gradient (`§g`)** support, and layout caching |
| **Angelica / Iris / OptiFine Safety** | Separate alpha blending (`glBlendFuncSeparate`) for Angelica `HUDCaching` offscreen FBOs, priority coordination with Angelica's `BatchingFontRenderer`, and live shaderpack detection (`IrisApi` / OptiFine) to automatically yield post-processing blur when shaderpacks are active |
| **Color Emoji & Shortcodes** | Bundled Google Noto Color Emoji (skin tones, ZWJ sequences, keycaps; flag emojis excluded) with Slack/Discord-style `:shortcode:` completion in chat and grapheme-safe cursor/deletion handling |
| **Modern Tooltips** | Rounded SDF frames, anti-aliased borders, and drop shadows; item rarity & title-color adaptive borders (including `§x`/`§g` extraction) with optional border color cycling; centered titles, title dividers, smooth Up/Down arrow-key scrolling for tall tooltips, **GTNHLib `RenderTooltipEvent`** bridge, and **AppleCore / AppleSkin** in-tooltip hunger & saturation icons |
| **Blurred & Animated Backgrounds** | Two-pass Gaussian blur and 1-to-4-corner gradient fade-in backgrounds behind GUI screens, configurable blur blacklist (automatically skipping opaque fullscreen maps such as JourneyMap / Xaero), and radial blur toggle |
| **Window Modes & Inactive Throttling** | Normal, fullscreen, borderless fullscreen, borderless maximized, windowed, and borderless windowed modes (`F11` toggle; LWJGL3ify also supports bordered maximized via SDL3); automatic FPS cap and smooth master volume reduction when unfocused or minimized |
| **Quality of Life** | Smooth scrolling for vanilla `GuiSlot` and Forge `GuiScrollingList`, 4x Zoom key (`C` by default, auto-yielding to OptiFine / Angelica Zoom), customizable loading completion "Ding" sound & volume (with taskbar attention flash on LWJGL3ify), singleplayer inventory pause, `Ctrl+Z` / `Ctrl+Y` text field undo/redo, Unicode line breaking, full-range GUI Scale slider, and automatic extra font registration (`config/ModernUI/fonts` & `resourcepacks`) |
| **Local Music Player** | Plays `.ogg` (Ogg Vorbis) and `.wav` files from the `music/` folder with a 60-band spectrum visualizer, bass particles, seekable progress bar, volume control, and playlist |
| **Settings Center (`Ctrl+K`)** | Forge uses the built-in Classic Settings Center (with hover tooltips, right-click **Reset to Default**, and quick access to Forge's `GuiConfig`); LWJGL3ify defaults to the full Material 3 Settings Center (with an option to switch back to Classic) |

### LWJGL3ify 3.x Edition Exclusives

- **Full Modern UI 3.13.0 Framework (`modernui-core` + `Arc3D Granite`)**: Dedicated UI thread and offscreen rendering on OpenGL 3.3+, exposing `MuiModApi`, `MuiScreen`, `SimpleScreen`, `MenuScreen`, `MinecraftSurfaceView`, `ContainerDrawHelper`, `ContainerMenuView`, and global pre-key / render frame hooks for 1.7.10 addon mods.
- **Material 3 Settings Center**: Navigation rail (Home / Preferences / Advanced Options / Music), 5-tab Preferences center (`config/ModernUI/framework.cfg`), hover tooltips on all options, right-click Reset to Default, 4-corner tooltip color picker, Preferred Font accordion with native SDL3 file dialog for `.ttf`/`.otf` fonts, and live GPU/text diagnostics.
- **Advanced Modern Text Engine (SDF + BitmapFont + ICU4J)**: GLSL SDF fill & 3x3 Gaussian stroke text shaders for crisp scaled/rotated 2D text and 3D world text (signs & nameplates via `MixinEntityRenderer`), dynamic Arc3D-packed glyph atlases, vanilla `ascii.png` bitmap mixing modes (`IGNORE_ALL`, `KEEP_ASCII`, `KEEP_OTHER`, `KEEP_ALL`, `ONLY_INCLUDE`), ICU4J Bidi & CSS line-break controls, and full GTNH `§x`/`§g` RGB & gradient support.

## Mod Ecosystem Compatibility

Verified together in a **21-mod (53 active FML mod containers)** GTNH / 1.7.10 test environment on **both Forge and LWJGL3ify editions** with **19 conditional Late Mixins** and zero extra runtime dependencies:

- **Core / Rendering**: UniMixins, LWJGL3ify 3.x, Angelica (Iris / HUDCaching / BatchingFontRenderer / Zoom), Hodgepodge (`§x`/`§g` text), GTNHLib (`RenderTooltipEvent`), OptiFine (reflection)
- **UI & Tooltips**: NEI / CodeChickenLib (`ITooltipLineHandler`), ModularUI 1 (GT5u), ModularUI 2, Waila, AppleCore (FML overlay takeover + 1.7.10 `icons.png` layout), AppleSkin (reflection), Applied Energistics 2 (GTNH)
- **Content & Magic / Tech Mods**: Thaumcraft 4, Baubles Expanded, BetterQuesting (GTNH), Forestry (GTNH), Tinkers' Construct + Mantle (`SmallFontRenderer` + `SmelteryGui`), JourneyMap (5.x & 6.x), Botania (orange/green theme preservation), CoFHCore / CoFHLib (Thermal / MFR / BigReactors), EnderCore / EnderIO, BuildCraft, IndustrialCraft 2 (unified upgrade tooltip card), Draconic Evolution

See **[COMPATIBILITY.md](COMPATIBILITY.md)** for the full version matrix, per-mod audit checklist, and known boundaries.

## Known Limitations

- **Flag Emojis**: Country flag emojis (~260 assets) are intentionally excluded to keep JAR size reasonable.
- **Forge Edition**: Due to Java 8 + LWJGL 2 constraints, `modernui-core`, Material 3 Settings Center, SDF text shaders, bordered maximized window mode, and native SDL3 file dialogs are exclusive to the LWJGL3ify 3.x edition.
- **Audio Formats**: The local music player supports `.ogg` and `.wav` (MP3 / FLAC are not supported).

## Building & Development Self-Tests

Requires **JDK 21 or 25** to run Gradle.

### Build Forge Edition (Universal Java 8)
```bash
cd forge
./gradlew build
# Output: forge/build/libs/modernui-forge-1.7.10-<version>.jar
```

### Build LWJGL3ify Edition (Java 21/25 + SDL3 + Modern UI 3.13.0)
```bash
cd lwjgl3ify
./gradlew build
# Output: lwjgl3ify/build/libs/modernui-lwjgl3ify-1.7.10-<version>.jar
```

> **Note on artifact versioning**: GTNHGradle derives `<version>` automatically from Git tags. When no release tag points to `HEAD` (or the working tree is dirty), Gradle produces a dev snapshot name. Tagging a clean release commit (e.g. `git tag 1.7.10-1.0.0`) or setting the `VERSION` environment variable produces a clean release filename.

### Development Runs & Self-Tests
```bash
# Forge edition: Java 8 client / LWJGL3ify 21-mod compat test / Dedicated Server check
cd forge
./gradlew runClient
./gradlew runClient25 -PcompatTest
./gradlew runServer --args=nogui

# LWJGL3ify edition: Material 3 + SDF framework self-test / 21-mod compat test
cd lwjgl3ify
MODERNUI_DEV_FRAMEWORKTEST=true ./gradlew runClient25
MODERNUI_DEV_SELFTEST=true ./gradlew runClient25 -PcompatTest
```

## License & Credits

- Licensed under **[LGPL-3.0-or-later](LICENSE)**. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).
- Unofficial Minecraft 1.7.10 port maintained by **Gvxwsur**, based on **[Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC)** and **[ModernUI / Arc3D](https://github.com/BloCamLimb/ModernUI)** by **BloCamLimb** (LGPL-3.0-or-later).
- Built with the GTNH **[ExampleMod1.7.10](https://github.com/GTNewHorizons/ExampleMod1.7.10)** / **GTNHGradle** / **UniMixins** toolchain.
- Color emoji assets from **[Google Noto Emoji](https://github.com/googlefonts/noto-emoji)** under the Apache License 2.0; see [common/src/main/resources/assets/modernui/emoji/license.txt](common/src/main/resources/assets/modernui/emoji/license.txt).
- Bundled fonts (**Inter**, **Source Han Sans CN**, **JetBrains Mono**, **mui-i18n-compat**) under the **SIL Open Font License 1.1 (OFL-1.1)**; see [common/src/main/resources/assets/modernui/font/OFL.txt](common/src/main/resources/assets/modernui/font/OFL.txt) and [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).

# Modern UI: Rewind (Minecraft 1.7.10)

An unofficial **Minecraft 1.7.10** port of [Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC) by BloCamLimb, built on the GTNH `ExampleMod1.7.10` (**GTNHGradle + UniMixins**) toolchain.

> **Client-side only** — safe to use on any vanilla or modded 1.7.10 server without installing it on the server (and side-safe if accidentally placed in a dedicated server's `mods/` folder).

## Single Universal JAR & Requirements

Modern UI: Rewind 1.7.10 compiles to Java 8 bytecode (via Jabel) and ships as a **single JAR** that runs on both classic Forge 1.7.10 and modern LWJGL3ify / GTNH setups:

| Environment | Loader / Runtime | Required Dependencies |
|---|---|---|
| **Classic Forge 1.7.10** | Minecraft Forge `10.13.4.1614` + **Java 8** | **[UniMixins](https://github.com/LegacyModdingMC/UniMixins)** (required) |
| **GTNH / LWJGL3ify** | Minecraft Forge `10.13.4.1614` + **[LWJGL3ify](https://github.com/GTNewHorizons/lwjgl3ify)** + **Java 17–25** | **[UniMixins](https://github.com/LegacyModdingMC/UniMixins)** (included in GTNH) |

All third-party mod integrations are **optional** with zero hard runtime dependencies beyond UniMixins.

## Features

| Feature | Description |
|---|---|
| **Modern Text Engine** | Replaces Minecraft's bitmap font with anti-aliased TrueType / OpenType fonts rasterized at actual display resolution (with automatic crisp scaling for `glScalef` text); per-character fallback font chains (CJK, RTL/Arabic shaping), full `§` formatting codes, **Hodgepodge / GTNH 24-bit RGB (`§x`) and per-character gradient (`§g`)** support, and layout caching |
| **Angelica / Iris / OptiFine Safety** | Separate alpha blending (`glBlendFuncSeparate`) for Angelica `HUDCaching` offscreen FBOs, priority coordination with Angelica's `BatchingFontRenderer`, and live shaderpack detection (`IrisApi` / OptiFine) to automatically yield post-processing blur when shaderpacks are active |
| **Color Emoji & Shortcodes** | Bundled Google Noto Color Emoji (skin tones, ZWJ sequences, keycaps; flag emojis excluded) with Slack/Discord-style `:shortcode:` completion in chat and grapheme-safe cursor/deletion handling |
| **Modern Tooltips** | Rounded SDF frames, anti-aliased borders, and drop shadows; item rarity & title-color adaptive borders (including `§x`/`§g` extraction) with optional border color cycling; centered titles, title dividers, smooth Up/Down arrow-key scrolling for tall tooltips, **GTNHLib `RenderTooltipEvent`** bridge, and **AppleCore / AppleSkin** in-tooltip hunger & saturation icons |
| **Blurred & Animated Backgrounds** | Two-pass Gaussian blur and 1-to-4-corner gradient fade-in backgrounds behind GUI screens, configurable blur blacklist (automatically skipping opaque fullscreen maps such as JourneyMap / Xaero), and radial blur toggle |
| **Window Modes & Inactive Throttling** | Normal, fullscreen, borderless fullscreen, borderless maximized, windowed, and borderless windowed modes (`F11` toggle); automatic FPS cap and smooth master volume reduction when unfocused or minimized |
| **Quality of Life** | Smooth scrolling for vanilla `GuiSlot` and Forge `GuiScrollingList`, 4x Zoom key (`C` by default, auto-yielding to OptiFine / Angelica Zoom), customizable loading completion "Ding" sound & volume, singleplayer inventory pause, `Ctrl+Z` / `Ctrl+Y` text field undo/redo, Unicode line breaking, full-range GUI Scale slider, and automatic extra font registration (`config/ModernUI/fonts` & `resourcepacks`) |
| **Local Music Player** | Plays `.ogg` (Ogg Vorbis) and `.wav` files from the `music/` folder with a 60-band spectrum visualizer, bass particles, seekable progress bar, volume control, and playlist |
| **Settings Center (`Ctrl+K`)** | Built-in Classic Settings Center with hover tooltips, right-click **Reset to Default**, live preview of tooltip/text/blur settings, and quick access to Forge's `GuiConfig` |

## Mod Ecosystem Compatibility

Verified together in a **21-mod (53 active FML mod containers)** GTNH / 1.7.10 test environment with **19 conditional Late Mixins** and zero extra runtime dependencies:

- **Core / Rendering**: UniMixins, Angelica (Iris / HUDCaching / BatchingFontRenderer / Zoom), Hodgepodge (`§x`/`§g` text), GTNHLib (`RenderTooltipEvent`), OptiFine (reflection)
- **UI & Tooltips**: NEI / CodeChickenLib (`ITooltipLineHandler`), ModularUI 1 (GT5u), ModularUI 2, Waila, AppleCore (FML overlay takeover + 1.7.10 `icons.png` layout), AppleSkin (reflection), Applied Energistics 2 (GTNH)
- **Content & Magic / Tech Mods**: Thaumcraft 4, Baubles Expanded, BetterQuesting (GTNH), Forestry (GTNH), Tinkers' Construct + Mantle (`SmallFontRenderer` + `SmelteryGui`), JourneyMap (5.x & 6.x), Botania (orange/green theme preservation), CoFHCore / CoFHLib (Thermal / MFR / BigReactors), EnderCore / EnderIO, BuildCraft, IndustrialCraft 2 (unified upgrade tooltip card), Draconic Evolution

See **[COMPATIBILITY.md](COMPATIBILITY.md)** for the full version matrix, per-mod audit checklist, and known boundaries.

## Known Limitations

- **Flag Emojis**: Country flag emojis (~260 assets) are intentionally excluded to keep JAR size reasonable.
- **Audio Formats**: The local music player supports `.ogg` and `.wav` (MP3 / FLAC are not supported).
- **UI Framework**: Unlike the 1.12.2 Cleanroom (Java 25) edition, the 1.7.10 branch targets a single universal Java 8-compatible JAR and uses the native Classic Settings Center rather than bundling `modernui-core` / Material 3.

## Building & Development

Requires **JDK 21 or 25** to run Gradle (Java 8 bytecode is produced automatically via Jabel).

### Build Production JAR
```bash
./gradlew build
# Output: build/libs/modernui-<version>.jar
```

> **Note on artifact versioning**: GTNHGradle derives `<version>` automatically from Git tags. When no release tag points to `HEAD` (or the working tree is dirty), Gradle produces a dev snapshot name like `modernui-<hash>-1-7-10+<longhash>[-dirty].jar`. Tagging a clean release commit (e.g. `git tag 1.0.0`) or setting the `VERSION` environment variable (e.g. `VERSION=1.0.0 ./gradlew build`) produces `modernui-1.0.0.jar`.

### Run Client / Server / Compatibility Self-Test
```bash
# Classic Forge (Java 8)
./gradlew runClient

# LWJGL3ify (Java 21 / Java 25)
./gradlew runClient21
./gradlew runClient25

# Dedicated Server isolation check
./gradlew runServer --args=nogui

# Full 21-mod ecosystem compatibility test (opt-in dev runtime deps only)
./gradlew runClient25 -PcompatTest
```

## License & Credits

- Licensed under **[LGPL-3.0-or-later](LICENSE)**. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).
- Unofficial Minecraft 1.7.10 port maintained by **Gvxwsur**, based on **[Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC)** by **BloCamLimb** (LGPL-3.0-or-later).
- Built with the GTNH **[ExampleMod1.7.10](https://github.com/GTNewHorizons/ExampleMod1.7.10)** / **GTNHGradle** / **UniMixins** toolchain.
- Color emoji assets from **[Google Noto Emoji](https://github.com/googlefonts/noto-emoji)** under the Apache License 2.0; see [src/main/resources/assets/modernui/emoji/license.txt](src/main/resources/assets/modernui/emoji/license.txt).
- Bundled fonts (**Inter**, **Source Han Sans CN**, **JetBrains Mono**, **mui-i18n-compat**) under the **SIL Open Font License 1.1 (OFL-1.1)**; see [src/main/resources/assets/modernui/font/OFL.txt](src/main/resources/assets/modernui/font/OFL.txt) and [THIRD_PARTY_NOTICES.txt](THIRD_PARTY_NOTICES.txt).

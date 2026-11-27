# Modern UI: Rewind

**Modern UI: Rewind** is an unofficial **Minecraft 1.12.2** port of [Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC) by BloCamLimb. It brings crisp TrueType typography, blurred animated GUI backgrounds, modern rounded tooltips, smooth scrolling, and quality-of-life enhancements back to 1.12.2 — available in both a **Forge (Java 8)** edition and a full-framework **Cleanroom (Java 25)** edition.

> **Client-side only** — safe to use on any vanilla or modded 1.12.2 server without installing it on the server.

---

## Which File Should I Download?

This project provides **two separate builds** for Minecraft 1.12.2. Install **only one** matching your loader:

### 1. Forge Edition (`modernui-forge-1.12.2-x.y.z.jar`) — Recommended for Standard Forge 1.12.2
- **Environment:** Minecraft 1.12.2 + Forge + **Java 8**
- **Required Dependency:** **[MixinBooter](https://www.curseforge.com/minecraft/mc-mods/mixinbooter) 8.0 or newer**
- **Best for:** Classic 1.12.2 modpacks (including RLCraft, OptiFine + shaderpacks, etc.) running on standard Forge.

### 2. Cleanroom Edition (`modernui-cleanroom-1.12.2-x.y.z.jar`, Beta) — Full Modern UI 3.13.0 Framework
- **Environment:** **[Cleanroom Loader](https://github.com/CleanroomMC/Cleanroom) 0.7.0-alpha or newer** + **Java 25**
- **Required Dependencies:** **None** — Cleanroom natively provides Mixin/MixinBooter support, and `modernui-core 3.13.0` + `Arc3D Granite` are bundled inside the JAR.
- **Best for:** Cleanroom 0.7+ setups wanting the full Material 3 Settings Center, SDF 3D world text shaders, native SDL3 file dialogs, and Cleanroom addon APIs.
- *(Note: Cleanroom 0.6.x is not supported because Cleanroom 0.7.0+ migrated from GLFW to SDL3.)*

---

## Key Features

### Crisp Modern Text Engine & Color Emoji
- Replaces Minecraft 1.12.2's bitmap font with anti-aliased **TrueType / OpenType** fonts rendered at your display's actual resolution.
- Full **CJK**, **BiDi / RTL** (Arabic shaping), and **Unicode line-breaking** support across chat, books, signs, and tooltips.
- Full support for all Minecraft `§` formatting codes (colors, bold, italic, underline, strikethrough, obfuscated).
- **Google Noto Color Emoji** support (including skin tones, ZWJ sequences, and keycaps) plus Discord/Slack-style **`:shortcode:`** replacement in chat (e.g., `:smile:`).
- **Shaderpack-friendly**: Uses RGBA8 white-RGB glyph atlases and preserves OpenGL shader state for compatibility with **OptiFine Shaders** and **Iris API** shaderpacks.
- Automatically registers custom `.ttf` / `.otf` fonts placed in `config/ModernUI/fonts/` or resource packs.

### Modern Tooltips
- Rounded tooltip frames with anti-aliased strokes, soft drop shadows, centered item titles, and title divider lines.
- **Adaptive border colors** derived from item rarity and title color (while preserving the signature pastel 4-color gradient on common items), with optional animated border color cycling.
- **Smooth Up/Down arrow-key scrolling** for tall tooltips (ideal for info-heavy modpacks).
- Can be customized in-game or toggled back to vanilla rectangles at any time.

### Blurred & Animated Screen Backgrounds
- Two-pass Gaussian blur behind open GUI screens with smooth fade-in animation and customizable 1-to-4-corner background tint.
- Configurable blur blacklist (excludes `GuiChat` by default) and optional radial blur shader effect.

### Window Modes & Quality of Life
- **Window Modes**: Normal, Fullscreen, Borderless Fullscreen, Borderless Maximized, Windowed, and Borderless Windowed (plus bordered Maximized on Cleanroom). Press `F11` to toggle between your chosen borderless mode and a normal window.
- **Inactive Window Throttling**: Automatically caps FPS and smoothly lowers master volume when Minecraft loses focus or is minimized.
- **Smooth Scrolling**: Damped inertial scrolling for vanilla selection lists (`GuiSlot`) and Forge scroll panels (`GuiScrollingList`).
- **Text Field Undo/Redo**: `Ctrl+Z` / `Ctrl+Y` / `Ctrl+Shift+Z` and grapheme-safe cursor movement in chat, anvils, and search boxes.
- **More QoL**: 4x **Zoom** key (`C` by default, auto-disabled if OptiFine is present), customizable game-loaded **"Ding"** notification sound (with taskbar flash on Cleanroom), optional singleplayer **Inventory Pause**, full-range **GUI Scale Slider** in Video Settings, and a built-in `.ogg` / `.wav` **Local Music Player** with a 60-band spectrum visualizer.

### In-Game Settings Center (`Ctrl + K`)
- Press **`Ctrl + K`** (or click **Config** in the Mods list) to configure everything live with instant preview.
- Every setting supports **hover tooltips** explaining what it does and **right-click → Reset to Default**.

---

## Cleanroom Edition Exclusives

When running the Cleanroom edition on **Cleanroom 0.7.0+**, you additionally get:
- **Full Modern UI 3.13.0 Framework (`modernui-core` + `Arc3D Granite`)** rendered via OpenGL 3.3+ on a dedicated UI thread.
- **Material 3 Settings Center** with Home dashboard, 5-tab Preferences (Screen, View, Font, Extension, Text (MC)), 4-corner tooltip color picker, native OS file picker for fonts, and Advanced developer tools.
- **SDF Modern Text Engine**: Distance-field text shaders for razor-sharp scaled/rotated 2D text and 3D world text (signs & nameplates), plus resource-pack `ascii.png` bitmap mixing modes (`IGNORE_ALL`, `KEEP_ASCII`, `KEEP_OTHER`, `KEEP_ALL`).
- **Developer / Addon Mod APIs**: `MuiModApi`, `MuiScreen`, `SimpleScreen`, `MenuScreen`, `MinecraftSurfaceView`, `ContainerDrawHelper`, and `ContainerMenuView`.

---

## Compatibility Notes
- **OptiFine**: Fully compatible on Forge 1.12.2 (including shaderpacks). Modern UI's Zoom automatically yields to OptiFine's Zoom, and blur/SDF shaders automatically respect active shaderpacks.
- **JEI / HEI / RLCraft**: Tested with JEI/HEI tooltips, Quality Tools, Reskillable, and large 1.12.2 modpacks.
- **Flag Emojis**: Country flag emojis are intentionally not bundled to keep file size reasonable.

---

## Credits & License
- **Modern UI: Rewind** is an unofficial Minecraft 1.12.2 port maintained by **Gvxwsur**, licensed under **LGPL-3.0-or-later**.
- Based on **[Modern UI for Minecraft](https://github.com/BloCamLimb/ModernUI-MC)** and **[ModernUI / Arc3D](https://github.com/BloCamLimb/ModernUI)** by **BloCamLimb** (LGPL-3.0-or-later).
- Color emoji artwork from **[Google Noto Emoji](https://github.com/googlefonts/noto-emoji)** (Apache License 2.0).

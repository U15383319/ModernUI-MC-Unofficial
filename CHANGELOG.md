# Changelog

All notable changes to **Modern UI: Rewind** (Minecraft 1.12.2) are documented in this file.

## [1.0.2] (Forge Release / Cleanroom Beta) - 2026-12-26

### Compatibility & Bug Fixes
- **Zero-Dependency Late Mixin Compatibility Layer (`ModernUILateMixins` / `CompatMixinPlugin`)**: Added client-only, class-guarded late compatibility mixins via MixinBooter / Cleanroom `ILateMixinLoader` for **CoFHCore** (`GuiContainerCore.drawTooltipHoveringText` — Thermal Expansion/Dynamics/Foundation), **Thaumcraft 6** (`UtilsFX.drawCustomTooltip`, preserving title coloring and stripping `@@` markers), **JourneyMap 5.x** (`JmUI.drawHoveringText`), **Immersive Engineering** (`ClientUtils.drawHoveringText`), and **McJtyLib / RFTools** (`GenericGuiContainer.drawHoveringText` for plain-text tooltips while preserving inline `ItemStack` icon tooltips), routing their custom hardcoded purple tooltip boxes through Modern UI's rounded tooltip renderer.
- **Universal Tweaks Smooth Scrolling Coexistence**: Replaced `@Redirect` on `Mouse.getEventDWheel()` in `MixinGuiScrollingList` (`@ModifyVariable` on stored wheel slot) and `MixinGuiSlot` (`@Inject` at priority `1100`), preventing Mixin launch crashes and double-scrolling when Universal Tweaks' Smooth Scrolling is enabled.
- **Universal Tweaks Uncap FPS & Inactive Throttling**: Moved `MixinMinecraft.onGetLimitFramerate` to `HEAD` (priority `900`) so inactive/minimized framerate throttling is no longer bypassed when Universal Tweaks' `Uncap FPS` is active.
- **Shaderpack & Fullscreen Map Blur Avoidance**: Updated `BlurHandler` to check `ModernUI.areShadersEnabled()` before loading `ShaderGroup` (automatically disabling vanilla blur post-processing while shaders are active) and to skip opaque fullscreen map screens (`Xaero's World Map`, `JourneyMap`) out of the box.
- **Compatibility Matrix**: Added `COMPATIBILITY.md` documenting audited 1.12.2 mods, runtime environments, known upstream conflicts, and planned compatibility audits.

## [1.0.1] (Forge Release / Cleanroom Beta) - 2026-12-25

### Improvements & Bug Fixes
- **Oracle JDK 8 Font Scaling & Bundled Font Lookup Fix**: Automatically detects and compensates Oracle JDK 8's proprietary T2K rasterizer bug that rendered `unitsPerEm=2048` CFF `.otf` fonts (`Inter Frozen Medium`) at `2.048x` size while keeping FreeType-based JVMs (OpenJDK / Azul / JDK 25) at `1.0x`. Cached real `Font.createFont(...)` instances per style slot so `Source Han Sans CN Medium` no longer falls back to `Dialog.plain` on Java 8 and `Inter Frozen Medium Italic` renders true italics.
- **Resource-Pack Bitmap Font Mixing (Forge & Cleanroom)**: Promoted `VanillaBitmapFont`, `defaultFontBehavior` (`IGNORE_ALL`, `KEEP_ASCII`, `KEEP_OTHER`, `KEEP_ALL`, `ONLY_INCLUDE`), `defaultFontRuleSet` (regex rules), and `bitmapOffset` to `common`, giving the Forge Java 8 edition full support for resource-pack pixel icons and PUA bitmap glyphs with automatic reload on resource pack changes.
- **Chat Emoji `:shortcode:` Autocomplete Popup**: Added `ChatEmojiCompleter` in `GuiChat` with live color-emoji candidates, Up/Down/Tab/Enter/Esc keyboard navigation, and mouse click/wheel support.
- **AppleSkin In-Tooltip Integration**: Added optional reflection-based `AppleSkinIntegration` (`appleSkinIntegration`, enabled by default) to draw hunger and saturation icons directly inside Modern UI's rounded tooltip frame (matching Minecraft 1.17+ UX) while suppressing AppleSkin's detached external box.
- **Forge 2D Scaled Text Clarity & Cleanroom Parity**: Added uniform 2D scale detection (`computeDeviceFontSize`) and `allowShadow` to the Forge text engine; added `config/ModernUI/bootstrap.properties` support for Cleanroom Arc3D context options and Traditional Chinese (`zh_tw.lang`) localization.
- **Bundled OFL-1.1 Fonts**: Bundled `Inter Frozen Medium` (Regular & Italic), `Source Han Sans CN Medium`, `JetBrains Mono Medium`, and `mui-i18n-compat` (under `SIL Open Font License 1.1`, with full copyright notices in `assets/modernui/font/OFL.txt` and `THIRD_PARTY_NOTICES.txt`), auto-registered in both Forge and Cleanroom builds. Aligned default font chain to upstream Modern UI 3.12+ (`Inter Frozen Medium` → `Source Han Sans CN Medium` → fallbacks → `mui-i18n-compat`).
- **Responsive Auto GUI Scale (`useNewGuiScale`)**: Added `MixinScaledResolution` and the `useNewGuiScale` option (enabled by default, matching Modern UI 3.12 / 1.20.1+ V4 scaling). High-resolution displays now pick a comfortable Auto scale (e.g., `4x` on 2K and `6x` on 4K instead of vanilla's `6x` and `8x/9x`), odd scales work under Unicode locales when the Modern Text Engine is enabled, and GUIs that rely on side margins (such as Enchanting Plus's Advanced Enchantment Table) no longer flip their info boxes over item slots.
- **Third-Party Tooltip Overlay Compatibility (Quark / AppleSkin)**: Applied `exactPositioning` sub-pixel offsets on the OpenGL ModelView matrix before posting `RenderTooltipEvent.PostBackground` and `RenderTooltipEvent.PostText`, eliminating relative jitter between Modern UI's tooltip frame and mod overlays (Quark Visual Stat Display, AppleSkin food overlay, etc.).
- **Non-Item Tooltip Layout & Multi-Tooltip Isolation**: Prevented `shouldShowTitleGap` from mistaking wrapped multi-line paragraphs or blank-line-separated info boxes (e.g. Enchanting Plus) for centered titles with dividers, and isolated per-frame state (`mNumDrawsInThisFrame`) when multiple tooltips render in the same frame.

## [1.0.0] (Forge Release / Cleanroom Beta) - 2026-11-27

Initial public release of **Modern UI: Rewind**, an unofficial Minecraft 1.12.2 port of Modern UI with separate **Forge (Release)** and **Cleanroom (Beta)** builds.

### Shared Features (Forge & Cleanroom)
- **Modern Text Engine & Typography**: Anti-aliased TrueType/OpenType font rendering, per-character fallback font chains (CJK, RTL/Arabic shaping, Unicode line breaking), full `§` formatting code support, and layout caching.
- **Shaderpack Compatibility**: Switched glyph atlases to white-RGB `RGBA8` textures and preserved OpenGL shader state so text and UI render crisply under OptiFine Shaders and Iris API shaderpacks.
- **Color Emoji & Shortcodes**: Bundled Google Noto Color Emoji (skin tones, ZWJ sequences, keycaps) with Slack/Discord-style `:shortcode:` replacement in chat and grapheme-safe cursor/deletion handling.
- **Modern Tooltips**: Rounded borders with anti-aliased strokes and drop shadows, rarity & title-color adaptive borders (preserving the default 4-color pastel gradient for common `§f` items), border color cycling, centered titles, title dividers, and smooth Up/Down arrow-key scrolling for tall tooltips.
- **Blurred & Animated Screen Backgrounds**: Two-pass Gaussian blur, 1-to-4-corner gradient fade-in backgrounds, configurable blur blacklist, and radial blur toggle.
- **Window Modes & Inactive Throttling**: Normal, fullscreen, borderless fullscreen, borderless maximized, windowed, and borderless windowed modes; automatic framerate cap and smooth master volume reduction when unfocused or minimized.
- **Quality of Life**: Smooth scrolling for vanilla `GuiSlot` and Forge `GuiScrollingList`, 4x Zoom key (auto-disabled with OptiFine), customizable loading completion "Ding" sound & volume, singleplayer inventory pause, `Ctrl+Z` / `Ctrl+Y` text field undo/redo, full-range GUI Scale slider, extra font registration (`config/ModernUI/fonts` & `resourcepacks`), and built-in `.ogg` / `.wav` local music player with 60-band spectrum visualizer.
- **Classic Settings Center (`Ctrl+K`)**: Animated native settings screen with hover tooltips, right-click **Reset to Default** context menu on every option, and quick access to Forge's `GuiConfig`.

### Cleanroom Edition Exclusives (`1.0.0` Beta, requires Cleanroom Loader ≥ 0.7.0-alpha)
- **Full Modern UI 3.13.0 Framework**: Bundled `modernui-core 3.13.0` and `Arc3D Granite` running on SDL3 / LWJGL 3 with dedicated UI thread, offscreen rendering, and legacy OpenGL compatibility state isolation (`GL_ALPHA_TEST` fix for clean partial-rect animations).
- **Material 3 Settings Center**: Full 5-tab Preferences center (Screen, View, Font, Extension, Text (MC)), Home dashboard, Advanced developer diagnostics, Music player, hover tooltips on all options, right-click Reset to Default, 4-corner tooltip color picker, and native SDL3 file dialog for loading external `.ttf`/`.otf` fonts.
- **Advanced Modern Text Engine**: GLSL SDF fill & stroke text shaders for crisp scaled/rotated 2D text and 3D world text (signs, nameplates), dynamic glyph atlases, vanilla `ascii.png` bitmap font mixing modes, and ICU4J line-breaking controls.
- **Modder APIs**: `MuiModApi`, `MuiScreen`, `SimpleScreen`, `MenuScreen`, `MinecraftSurfaceView`, `ContainerDrawHelper`, `ContainerMenuView`, and global pre-key / render frame hooks.
- **SDL3 Enhancements**: Native bordered maximized window mode and taskbar attention flashing when loading finishes in the background.
- **Build & Packaging**: Explicit `cleanroom@[0.7.0-alpha,)` dependency check, full Mixin `@Shadow` SRG remapping (`reobfJar`), and bundled `LICENSE` + `THIRD_PARTY_NOTICES.txt`.

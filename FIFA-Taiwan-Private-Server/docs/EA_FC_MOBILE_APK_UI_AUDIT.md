# EA SPORTS FC Mobile APK UI / Asset Audit

Source inspected: `ea-sports-fc-mobile-27-fifa-soccer-15-5-04.apk` supplied in this conversation.

## Verified package inventory

- APK size: 130,736,021 bytes.
- ZIP entries: 1,585.
- `assets/` entries: 539.
- `assets/Data/DynamicAssets/android/`: 509 files, about 44.0 MB uncompressed.
- Dynamic asset image files: 456 recognized PNG/JPEG images (448 PNG, 8 JPEG).
- Published fonts: 15 files under `assets/project/published/fonts/`.
- Main game native library: `libFIFAMobileNeon.so` for ARM64 and ARMv7.
- Android layout `res/layout/main.xml` hosts `com.ea.ironmonkey.IsisSurfaceView`, indicating that the game surface is rendered by the engine rather than a set of ordinary Android XML screens.
- `assets/Data/FIFA/files.big` is 23,408 bytes and contains game/controller configuration strings. It is not a readable catalogue of every screen.
- `res/raw/logo.mp4` is present and is 4.12 seconds long.

## UI-related resources identified

### Startup and loading
- `assets/Data/DynamicAssets/android/splash19.xml` defines splash resources, splash backgrounds, loading tips, and dynamic view bindings.
- The XML references splash background resources including `VcYiVy5zIH`, `57dAenpMR3`, and `KA4U5u347Q`.
- `res/raw/logo.mp4` contains a 4.12-second MP4.
- Android splash layouts are also present under `res/layout/splash_screen.xml` and `res/layout/splash_screen_letterbox.xml`.

### Visual asset families seen in the dynamic image set
- Football stadium / pitch background artwork.
- Promotional player portraits and player-card imagery.
- Login / splash backgrounds and branded promotional banners.
- Card frames, panel backgrounds, gradients, and decorative textures.
- Small interface symbols, arrows, pointer / gesture indicators, and button-like elements.
- Lighting, particle, mask, and material textures used by the game renderer.

The dynamic filenames are mostly opaque hashes, so a reliable one-to-one screen/component map cannot be recovered from filenames alone.

### Fonts
The published font directory includes DIN / DIN Pro variants, DIN Arabic variants, Noto Sans SC, Posterama variants, and Teko. This confirms multiple language and display-font resources are packaged.

### Rendering / engine evidence
- `res/layout/main.xml` references `com.ea.ironmonkey.IsisSurfaceView`.
- The package includes `libFIFAMobileNeon.so` and FIFA shader files under `assets/Data/FIFA/shaders/`.
- This points to engine-rendered UI and game scenes. The standard Android `res/layout/` folder mostly contains Android framework / SDK dialogs and wrapper layouts, not the complete FC Mobile menu system.

## What this audit does and does not establish

This inventory confirms the presence and broad categories of UI resources. It does **not** expose a complete screen-by-screen UI specification or a complete mapping from hashed assets to every menu. The actual screen composition is handled by the proprietary game engine and its packaged data.

For FIFA Taiwan Edition, the safe implementation path is to build original native Android screens that follow broad interaction patterns (home hub, squad, market, mode selection, settings, loading) while using original or properly licensed artwork and fonts. This project should not copy EA's proprietary UI code, protected engine, or redistribute its asset bundle.

## Next implementation target

Replace the current placeholder home menu with an original native screen flow:
1. Intro / loading transition.
2. Home hub.
3. Squad screen.
4. Player market and player detail.
5. Game mode selection.
6. Settings and language selection.

Keep the Taiwan Edition data model and fictional player / club catalogue independent from EA services.

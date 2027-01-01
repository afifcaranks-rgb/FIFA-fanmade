# FC Mobile APK inspection and original UI implementation

## Reference file
- File: `ea-sports-fc-mobile-27-fifa-soccer-15-5-04.apk`
- Size observed during inspection: 130,736,021 bytes
- ZIP entries: 1,585
- This APK was supplied by the project owner for inspection.
- A copy could not be saved to ChatGPT Library because the Library storage quota was full. The APK remains attached to the original conversation, not this repository.

## Confirmed structural findings
- Android resource layouts include `res/layout/main.xml`, `res/layout/video.xml`, `res/layout/splash_screen.xml`, and `res/layout/splash_screen_letterbox.xml`.
- `main.xml` contains an `com.ea.ironmonkey.IsisSurfaceView` view. This indicates that the main game presentation is not represented by ordinary Android XML layouts alone.
- The package contains `assets/Data/FIFA/files.big` and many hashed files under `assets/Data/DynamicAssets/android/`.
- The package includes a native library named `libFIFAMobileNeon.so`, fonts, shaders and other engine resources.
- The package includes `res/raw/logo.mp4`. This is an APK resource, distinct from any separately supplied user video.
- The APK contains proprietary EA code, artwork, branding and other protected resources.

## Implementation boundary
This project will not transplant EA's proprietary source, complete UI artwork, player portraits, logos, textures, or protected engine resources into the fan project. The inspection is used to understand broad UX patterns and screen categories. The Android app now uses original native Android views and original fictional content.

## Native UI now implemented
- Home / club hub
- Squad overview with a 4-3-3 pitch layout
- Fictional transfer market listing
- Match center with Quick Match, Season, Training and Skill Challenge
- Settings overview
- Bottom navigation between all five sections

The screens are native Android views. No WebView is used. Player and club data shown in this UI are demo placeholders until connected to the project's local backend.

## Not yet implemented
- Real match gameplay
- Editable squad slots and player selection
- Backend account/session integration in the Android client
- Audio/graphics settings behavior
- Licensed artwork or user-provided original assets

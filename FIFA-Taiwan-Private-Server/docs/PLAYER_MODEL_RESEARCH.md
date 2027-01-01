# Player model research

## EA FC Mobile APK supplied for reference

The earlier APK inventory found `assets/Data/FIFA/files.big`, hashed DynamicAssets files, native engine libraries, fonts and shaders. The initial loose-file scan did not find obvious FBX, OBJ, GLTF, GLB or standalone mesh files.

That does **not** prove that the archive contains no player geometry: the game uses packed/proprietary resources and the main rendering path is native. This project will not copy EA's protected player meshes, portraits, textures or engine resources into its own APK, and will not attempt to bypass protection. The APK remains a visual/UX reference only.

## Candidate independent player model

- Name: Footballer Character
- Format: GLB (glTF 2.0)
- Published size: about 1.4 MB
- Published geometry: 19,540 triangles, one mesh, three embedded textures
- License stated by publisher: CC0 1.0 Universal
- Source: https://mint.gg/free-3d-models/footballer-character
- Direct model URL: https://mint.gg/free-3d-models/download/footballer-character.glb

Important limitation: the published model is a **static pose**, with no skeleton, skin weights or animation clips. It can be used as a visual reference/card render, but is not ready for running, kicking or other in-game animation.

## Integration status

- Research recorded; binary model has not yet been added to the repository.
- The model download could not be retrieved in this build session, so no model file is claimed as included.
- Next technical requirement for a playable 3D character: obtain a model with a humanoid rig and compatible animation clips, then integrate a GLB-capable renderer into the Android game. The current app is a native 2D UI prototype and does not yet render 3D gameplay.

## Existing original artwork

`android/app/src/main/java/com/afifi/fifataiwan/GameArtView.java` draws original stadium, pitch and player-card artwork for the current UI. It is not a 3D player mesh.

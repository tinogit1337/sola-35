# Sola 35 · 1.1
A color-only Android camera. The APK is a debug-signed local build. Open it on your phone to install, then grant camera access. Requires Android 10 or later and OpenGL ES 3.0. All processing happens locally. There is no network permission.

## Shutter feedback
When exposure starts, a soft two-part shutter sound plays with a brief vibration. Silent and vibrate modes mute the sound. Touch feedback follows Android settings. Devices without amplitude control use a single system tap. The wave file is bundled in the app. Run python3 shutter.py at the project root to regenerate it.

## Shoot
- Swipe horizontally over the numbered arc. A tap on a tick selects it. Tap the film name to advance. The last selected film is remembered.
- Tap the sliders to open the adjustment dial. Tap the arrows to change controls. Swipe the scale or tap a value. Hold the control name for half a second and release to reset that setting. Tap the film icon to return. Each film remembers its own adjustments.
- Exposure adjusts rendered brightness. Warmth, tint, color, contrast, shadows, highlights and grain are offsets from the profile. Strength runs from 0 to 10 and blends the profile with the original camera rendering. At 0, manual adjustments still apply.
- Tap the preview to focus on supported cameras. Pinch or use the lens labels to zoom on supported Android 11+ cameras. The camera decides when to switch physical lenses. The grid and continuous torch are at the top.
- Use the shutter or a volume key. Wait for the white shutter to return. Tap the thumbnail for the last shot. The lower right button switches cameras.
- The interface stays vertical when the phone turns. JPEG orientation follows the phone. Processed photos appear in DCIM/Camera, up to 13.5 MP with a preference for 4 by 3. Only the styled JPEG is saved.

## Film notebook
These are original approximations of the color characteristics described in [Fujifilm's catalog](https://www.fujifilm-x.com/es-es/products/film-simulation/) and [guide to film modes](https://www.fujifilm-x.com/en-gb/learning-centre/get-to-grips-with-film-simulation-modes/). They are independent of Fujifilm and Kodak.

| Dial | Look | Rendering intent |
| --- | --- | --- |
| 01 | Kodak Gold V2 | Warm mids, soft detail, gently opened shadows, prominent coarse grain |
| 02 | Provia | Balanced daylight color |
| 03 | Velvia | Strong saturation and deep contrast for landscapes |
| 04 | Astia | Lively color with gentler contrast |
| 05 | Classic Chrome | Restrained color with cool, defined shadows |
| 06 | Classic Neg. | Hard contrast, green undertones and warm light |
| 07 | Nostalgic Neg. | Amber highlights and textured shadows |
| 08 | Reala Ace | Neutral color with a firmer tone curve |
| 09 | Pro Neg. Hi | Portrait color with clear separation between tones |
| 10 | Pro Neg. Std | Gentle gradients and subdued saturation |
| 11 | Eterna | Soft cinematic color and lifted blacks |

### Gold reference
[Anders Lindborg's recipe published by Ritchie Roesch on Fuji X Weekly](https://fujixweekly.com/2022/01/18/fujifilm-x-trans-iv-film-simulation-recipe-kodak-gold-v2/) starts with Classic Chrome and DR200. Its reference settings are 5800 K with R+2/B+4, highlights 0, shadows −1, color −1, sharpening −1, clarity −2, noise reduction −4, strong large grain, weak Color Chrome and no Color Chrome Blue. The recipe suggests auto ISO up to 6400 and typically 0 to +⅔ EV.

Sola models the visual effect with tone curves, selective color shifts, slight diffusion and grain. Camera2 supplies auto white balance and exposure. The shader works on processed RGB and cannot reproduce the original sensor response, recover clipped highlights, or apply Fujifilm's proprietary algorithms. Pixel Camera HDR processing is outside this app. Preview and still use the same shader but the camera can render the two streams differently.

## Build and verification
Open this folder in Android Studio or use JDK 17, Android SDK 35 and the included Gradle wrapper. Set ANDROID_HOME and run `./gradlew assembleDebug`. The output is in app/build/outputs/apk/debug. Film.java contains the shader and profile table, Finder.java handles preview transforms, Panel.java draws the controls, and Main.java handles Camera2 and MediaStore.

Tested on an Android 16 emulator with simulated cameras. Verified live preview orientation, film switching, warmth adjustment, rear and selfie capture, and three published MediaStore rows. Physical Pixel 11 Pro color, speed, lens switching, focus, torch and full-resolution memory usage remain unverified.

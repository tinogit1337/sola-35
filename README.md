# Sola 35 · 1.2
**Sola 35 is an early test project.** Try the Android app, share feedback, report bugs, and help improve the code through issues and pull requests. The camera and film looks are still being developed and tested on more devices.

I'm a software developer from Germany and photography is one of my hobbies. I used AI as a development assistant while building Sola. The color looks are inspired by Fujifilm film simulations and published recipes. They are original approximations of those looks, and their appearance depends on the phone and scene. Sola is an independent project and is not affiliated with Fujifilm or Kodak.

I hope to release Sola on Google Play and the Apple App Store in the future. An iOS app has not yet been built, and store releases depend on development and approval. I am considering a future price of around €0.50 to help cover costs and support the project. Nothing has been finalized.

Donations to support development are welcome. A donation link will be added when one is available. You can also help by testing the app, suggesting improvements, or contributing code.

## Deutsch

**Sola 35 befindet sich in einer frühen Testphase.** Probier die Android-App aus, melde Fehler und hilf gerne über Issues oder Pull Requests bei der Weiterentwicklung.

Ich bin Softwareentwickler aus Deutschland und fotografiere in meiner Freizeit. Bei der Entwicklung habe ich KI als Hilfe eingesetzt. Die Filmstile orientieren sich an Fujifilm-Filmsimulationen und veröffentlichten Rezepten. Es sind eigene Annäherungen, deren Ergebnis vom Smartphone und Motiv abhängt. Das Projekt ist unabhängig von Fujifilm und Kodak.

Ich möchte Sola später im Google Play Store und im Apple App Store veröffentlichen. Eine iOS-Version existiert noch nicht. Die Veröffentlichung hängt von der weiteren Entwicklung und den jeweiligen Freigaben ab. Als möglichen späteren Preis überlege ich etwa 50 Cent, um Kosten zu decken und das Projekt zu unterstützen. Das ist noch nicht entschieden.

Spenden zur Unterstützung sind willkommen. Ein Spendenlink folgt, sobald einer verfügbar ist. Auch Tests, Feedback und Beiträge zum Code helfen mir sehr.

## Try it

Download the Android APK from [Releases](https://github.com/tinogit1337/sola-35/releases/latest). Open an [issue](https://github.com/tinogit1337/sola-35/issues) to report a problem or suggest an idea. Source code is available for inspection and contributions. No open-source license has been selected yet.

A color-only Android camera. Release builds retain the original app signing identity. Open it on your phone to install, then grant camera access. Requires Android 10 or later and OpenGL ES 3.0. Photos are processed locally. Network access is used for GitHub update checks.

## Updates

Download new builds from [Releases](https://github.com/tinogit1337/sola-35/releases/latest). Android may ask you to confirm installation. The existing in-app updater was designed for private GitHub access and currently asks for a personal token. You can update using the release download without supplying a token.

The main branch builds signed releases through GitHub Actions. Only trusted maintainers should have repository write access because release workflows can use signing secrets.

## Print frame · 余白
Tap the **4 ∶ 3** frame icon in the top bar. Choose **No border** (default), **White border**, or **White border + caption**. Sola remembers your choice. The setting applies to new photos at shutter time. The preview shows the entire image without the paper. No existing photos change.

White margins are added around the photograph after color processing. The captioned option adds a small sun mark, English and Japanese film names, and bilingual aperture, shutter and ISO labels below the photograph. Exposure values come from the camera capture and JPEG metadata. A dash means the camera did not supply the value. Only one JPEG is saved per capture, with your chosen frame included. Its outer dimensions grow to preserve the original image without cropping.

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

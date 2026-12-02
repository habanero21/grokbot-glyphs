# Unofficial GrokBot Glyphs for Nothing 3

Five animated characters for the Glyph Matrix on Nothing Phone (3): Hex, Cloud, Burst, Drop, and Triangle. Each one is a 25×25 silhouette with two dark vertical eyes. The eyes blink and look around.

**This is an unofficial toy app. It is not affiliated with, endorsed by, or made by xAI, Grok, or Nothing.**

The matrix itself is one brightness per LED, not a colour display. On the phone the shapes are white. Eyes stay unlit. The colour frames are for the phone's screen, the Glyph Toy list, and the preview sheet.

![Preview sheet of the five characters](docs/glyph-preview-sheet.png)

## Install from a Release

A signed APK is attached to [Releases](https://github.com/habanero21/grokbot-glyphs/releases). You need a Nothing Phone (3) running Android 14 or later.

1. Download `grokbot-glyphs-v1.0.2.apk` from the latest release (or copy it onto the phone).
2. Open the APK. Allow installs from that source when Android asks. It is a sideload, signed with a release key, not a Play Store listing.
3. Open **Unofficial GrokBot Glyphs for Nothing 3** once.

### Turn the toys on

1. Tap **Open Glyph Toys**. That starts Nothing's toys manager (`com.nothing.thirdparty` / `ToysManagerActivity`). The same screen is Settings, Glyph Interface, Glyph Toys. Nothing says that shortcut needs a system build from 20250829 or later. If the button does nothing, open that settings page yourself.
2. Move Hex, Cloud, Burst, Drop, and Triangle from disabled to active.
3. Short-press the Glyph button until one of them is showing. Leave it selected and the animation keeps running. Long-press to wink.

These are not always-on toys. They run while selected. They do not replace the always-on glyph.

### Notifications

A notification listener can play a character on the matrix when a Grok Bot notification names one. Aliases, packages, and the duration are editable in the app.

1. In the app, tap **Grant notification access** and allow Unofficial GrokBot Glyphs. Android will not show an in-app permission dialog for this. The switch lives under Settings, Apps, Special app access, Notification access.
2. In the phone's app info for Unofficial GrokBot Glyphs, set battery use to **Unrestricted**. Doze can delay a listener that is being throttled. Do not force-stop the app. A force-stop disables the listener until you open the app again.
3. Grok Bot has to be allowed to notify, and the bot's own notification switch has to be on.

The listener reads the package name, channel, title, text, big text, subtext, conversation title, messaging-style sender, shortcut id, and any other short string extras. It matches those against the alias list as whole words. The longest alias wins, so "burst code" beats "burst", and "cloud" does not match inside "cloudy".

The default package is `ai.x.grok.bot`. If the log stays empty, tap **Record the next notification**, trigger a bot, and put the package you see into the packages field. Then fix the aliases to match the title the phone actually shows. The log stays on the phone. Clear it in the app. It is excluded from backup.

The shipped aliases are the public shape names: hex, cloud, burst, drop, triangle. Add the words your own notifications use under **Who is who**. Those words stay on the phone.

**Play on the matrix** in the app is the test that does not need a notification. It uses the same frames.

## Build from source

Android Studio (a current release), JDK 17, and Android SDK 35.

### Get the Glyph Matrix SDK

The Glyph Matrix library is **not** in this repository. It is Nothing's `glyph-matrix-sdk-2.0.aar` from the [GlyphMatrix-Developer-Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit), used under Nothing's own licence.

1. Download `glyph-matrix-sdk-2.0.aar` from that repository.
2. Create `app/libs/` if needed, and save the file as `app/libs/GlyphMatrixSDK.aar` (the filename their integration note uses). It is their binary, not rewritten.

### Compile

1. Open this directory in Android Studio and let Gradle sync.
2. If Gradle asks for an SDK, point it at an SDK that has platform `android-35` and build-tools `35.0.0` or `35.0.1`.

From a shell, with `ANDROID_HOME` set:

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

The debug APK is `app/build/outputs/apk/debug/app-debug.apk`. A release build (`:app:assembleRelease`) needs a local signing properties file; see below. Do not commit a keystore or passwords.

USB debugging on, phone unlocked, then:

```bash
adb install -r path/to/grokbot-glyphs-v1.0.2.apk
```

Regenerate the preview sheet and the toy thumbnails, after `pip install pillow`:

```bash
python3 tools/glyph_shapes.py
```

If you change a silhouette, copy the new mask strings into `app/src/main/java/dev/adam/grokbotglyphs/art/Silhouettes.kt`. The eyes are drawn in `CharacterArt.kt`, not in the mask.

Release signing is read from a properties file pointed to by the `RELEASE_SIGNING_PROPERTIES` environment variable, the `release.signing.properties` Gradle property, or that same key in `local.properties` (which is gitignored). The properties file and the keystore stay off the repository. Keep them if you ship later updates: Android will not install an update signed with a different key.

## How a frame is sent

Toys bind when Nothing selects them. `Common.getDeviceMatrixLength()` decides the device. 25 registers `Glyph.DEVICE_23112` (Phone (3), model A024 in the SDK). 13 registers `Glyph.DEVICE_25111p` and the 25×25 frame is scaled down, which will look coarse. Anything else, including 0, is refused. The SDK returns 0 when `Build.MODEL` is neither Phone (3) nor Phone (4a) Pro.

Toy frames go through `setMatrixFrame`. Notification and in-app playback go through `setAppMatrixFrame`, which Nothing documents for system builds dated 20250801 or later. If that call throws, playback tries `setMatrixFrame` once and says so on screen.

Each LED is 0 or 2047. 2047 is the maximum Nothing confirmed for the raw `int[]` passed to `setMatrixFrame`. The separate `setBrightness` on a `GlyphMatrixObject` is capped at 255. This app does not use that object path. The official example's random-grid toy fills the raw array with values up to 2047.

The manifest permission `com.nothing.ketchum.permission.ENABLE` is required by the kit. It is not a switch you tap. `NothingKey` meta-data is set to `test`, which is what Nothing's example project ships. The SDK 2.0 client does not read that key. The system service might.

## Limits

**Screen off.** The listener does receive notifications with the screen off, and the player takes a short partial wake lock so the CPU stays up for the animation. Nothing's Matrix docs do not say that `setAppMatrixFrame` lights the LEDs while the screen is off. Always-on behaviour is a different feature: an AOD toy gets `EVENT_AOD` about once a minute, and only if it is the selected always-on toy. These five toys do not opt into that, because it would replace the always-on glyph with a looping character. Treat screen-off playback as unproven. If the log says a bot was played and the back of the phone stayed dark, the listener ran and the matrix call did not show.

**The system's own notification glyphs.** Nothing OS has its own glyph for notifications (`com.nothing.glyphnotification` on the device). A Grok Bot notification can start that at the same time as this app. Nothing's docs say a Glyph Toy outranks third-party app frames, and that pressing the Glyph button takes the matrix back. If the back of the phone sticks off afterwards, lock and unlock, or press the Glyph button. This app tries not to hold the matrix: it plays, sends a blank frame, calls `turnOff`, `closeAppMatrix`, and `unInit`, and a selected toy skips its own frames while that playback is running.

**How long.** Default is 4 seconds. The slider goes from 1.5 to 12. Then the app releases the matrix so a toy or the system glyph can use it. The same bot will not restart the animation more than once every 2.5 seconds.

**What you have to grant.** Notification access, as above. Battery unrestricted is worth doing. The Glyph permission is only the manifest entry. No network permission. The app does not sign in to anything.

## Licence

The source and assets in this repository are under the [MIT License](LICENSE), copyright 2026 Adam Morris.

Nothing's Glyph Matrix SDK is **not** covered by that licence. It is licensed under Nothing's Glyph SDK End User License Agreement in the [GlyphMatrix-Developer-Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit). Do not add the `.aar` to this repository.

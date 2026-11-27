# Tide

A fast, minimal home screen for Fire TV. It shows your photo, a clock, and only the apps you use:
**Apple TV · TBN · Prime Video · Settings · All Apps**. There are no ads and no rows of
suggestions. It's plain Java with no libraries, so it opens instantly.

**Design:** the photo is the hero. A large serif clock sits in the sky, with the date above it in
spaced capitals. Along the bottom is a single line of spaced capitals (Apple TV, TBN,
Prime Video, Settings, All Apps), and a small dot glides under whichever is selected. The
vignette and fades are baked into the photo, so the TV draws a single image. All Apps uses the same
type on a softened, darkened version of the photo. Typefaces: Instrument Serif and Inter (both
SIL Open Font License, see `app/src/main/assets/fonts/`).

## Install (takes about 5 minutes, all with the TV remote)

1. **Turn on developer options.** Go to *Settings → My Fire TV → About*. Click the device name
   (e.g. "Fire TV Stick 4K") 7 times until it says you're a developer.
2. **Install Downloader.** Search the Appstore for **Downloader** (orange icon, by AFTVnews)
   and install it.
3. **Allow it to install apps.** Go to *Settings → My Fire TV → Developer options →
   Install unknown apps*, and turn **Downloader** on.
4. **Get Tide.** Open Downloader and type this address:

   `github.com/austincwatson/Vibe/releases/latest/download/Tide.apk`

   Choose **Install**, then **Done**. Downloader will offer to delete the APK. Say yes.
5. **Open Tide** from *Your Apps*.

## Make the Home button open Tide

Fire TV doesn't let you choose a different home app, so Tide includes a small helper. It notices
when the stock home screen opens and switches to Tide instead. It reads nothing on your screen.

- On Tide, press the **☰ (menu)** button. This opens Accessibility settings. Turn on
  **Tide home button**.
- If it's not listed there (some Fire OS versions hide sideloaded helpers), run these from a
  computer on the same Wi-Fi with `adb` installed. Find the TV's IP address in
  *Settings → My Fire TV → About → Network*, and turn on *ADB debugging* in Developer options.

  ```
  adb connect <TV-IP>
  adb shell settings put secure enabled_accessibility_services com.vibe.tide/com.vibe.tide.HomeWatcher
  adb shell settings put secure accessibility_enabled 1
  ```

You may see the stock home screen for a split second before Tide appears. That's normal.

To get back to Amazon's home screen, open **All Apps → Fire TV Home**. Tide stays out of the way
for 2 minutes. To turn Tide off completely, switch off the helper in Accessibility, or uninstall
the app.

## Remote

| Button | On Tide |
| --- | --- |
| ◀ ▶ / OK | Move along the menu / open |
| ☰ menu | Turn on the Home-button helper (once). After that, it opens All apps. |
| Home | Back to Tide, with the first item selected |
| Back | Does nothing (this is home) |

## Updating

Every push to this repo builds a new `Tide.apk` with GitHub Actions and publishes it as the latest
release. To update, enter the same Downloader address again. It installs over the old version, and
your settings stay as they are.

## Changing things

- **Apps:** `PINS` in `app/src/main/java/com/vibe/tide/Apps.java`
- **Background:** `bg.jpg` (home, with vignette and fades baked in) and `bg_dim.jpg` (All Apps) in
  `app/src/main/res/drawable-nodpi/`. Both are 1920×1080 and made from the original photo.
- **Layout and sizes:** `MainActivity.buildUi()`

# Tide

A fast, minimal home screen for Fire TV: a large serif clock and only the apps you use
(**Apple TV · TBN · Prime Video**, then **Settings · All Apps**). There are no ads and no rows of
suggestions. It's plain Java with no libraries, so it opens instantly. It's plain Java with no libraries, so it opens instantly.

**Design:** a grainy earth-tone gradient (olive, umber, ochre, clay). On the left is the time in
large Instrument Serif numerals, with the date in italic below it ("Friday, the twenty-seventh"). On
the right, the apps are set in large Inter for easy reading at a distance. A cream pill slides behind
the selected app, and its text darkens as the pill arrives. All Apps uses the same layout,
with a serif title and a scrolling list.

**Motion:** when home appears, the clock rises into place, the date follows, and the apps drift in
one after another. The pill glides with a spring-like settle and gives a small squeeze when you press OK.
The screen then brightens, grows slightly, and fades into the app. When the minute changes, only the
digits that changed roll. The gradient drifts very slowly behind everything while the grain stays
still. That drift steps a fraction of a pixel a few times a second, so it costs the TV almost
nothing, and it stops if you turn animations off in the Fire TV's accessibility settings.

Fonts: Instrument Serif and Inter (SIL Open Font
License, see `app/src/main/assets/fonts/`).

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
| ▲ ▼ / OK | Move through the list / open |
| ☰ menu | Turn on the Home-button helper (once). After that, it opens All apps. |
| Home | Back to Tide, with the first item selected |
| Back | Does nothing (this is home) |

## Updating

Every push to this repo builds a new `Tide.apk` with GitHub Actions and publishes it as the latest
release. To update, enter the same Downloader address again. It installs over the old version, and
your settings stay as they are.

## Changing things

- **Apps:** `PINS` in `app/src/main/java/com/vibe/tide/Apps.java`
- **Background:** `earth.jpg` (smooth gradient) plus `grain.png` (a 256 px film-grain tile drawn at
  native pixels) in `app/src/main/res/drawable-nodpi/`
- **Colors and type:** `PillList.java` (cream, ink, the pill) and `Ui.java` (type styles)
- **Layout and sizes:** `MainActivity.buildUi()`
